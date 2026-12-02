package io.github.fiftieshousewife.airgap.dialects;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;

// A stand-in connection as the application sees it: its metadata names the database it stands in for, when the
// dialect gives one, so tools that write SQL for the database they find write that database's; and every statement,
// given to the connection or to a statement it made, passes through Statements first, a skipped one doing nothing,
// one H2 rejects tried once more as the rules for that error rewrite it, and one H2 ran told to the rules; a statement
// skipped as it is prepared is one that does nothing when run; each is told to a StatementListener as it was sent;
// statements are made scrollable where the dialect says. Built with the application's own JDBC interfaces.
final class StandInConnection {

    private static final Object[] SKIP = new Object[0];

    private final ClassLoader loader;
    private final Dialect dialect;
    private final Statements statements;
    private ListenedCall listened;

    StandInConnection(final ClassLoader loader, final Dialect dialect, final Statements statements) {
        this.loader = loader;
        this.dialect = dialect;
        this.statements = statements;
        this.listened = new ListenedCall(StatementListener.NONE, dialect.getName());
    }

    StandInConnection listeningTo(final StatementListener listener) {
        this.listened = new ListenedCall(listener, dialect.getName());
        return this;
    }

    Object of(final Object connection) throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.Connection", false, loader);
        return Proxy.newProxyInstance(loader, new Class<?>[] {type},
                (proxy, method, arguments) -> listened.call(method, arguments,
                        () -> answer(connection, method, arguments)));
    }

    private Object answer(final Object connection, final Method method, final Object[] arguments) throws Exception {
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return makesStatements(method) ? doingNothing(method.getReturnType()) : null;
        }
        final Object answer = scrolls(method) ? Calls.scrollable(connection, method.getName(), given)
                : retried(method, connection, given);
        if (namesItsDatabase(method)) {
            return Metadata.naming(dialect.getProduct(), answer, loader);
        }
        return makesStatements(method) ? statement(answer, method.getReturnType()) : answer;
    }

    // A plain createStatement() or prepareStatement(sql), where the dialect's results can always be scrolled back
    private boolean scrolls(final Method method) {
        return dialect.isScrollingResults() && (isPlainCreate(method) || isPlainPrepare(method));
    }

    private static boolean isPlainCreate(final Method method) {
        return "createStatement".equals(method.getName()) && method.getParameterCount() == 0;
    }

    private static boolean isPlainPrepare(final Method method) {
        return "prepareStatement".equals(method.getName()) && method.getParameterCount() == 1;
    }

    private boolean namesItsDatabase(final Method method) {
        return "getMetaData".equals(method.getName()) && dialect.getProduct() != null;
    }

    private static boolean makesStatements(final Method method) {
        return method.getName().startsWith("createStatement") || method.getName().startsWith("prepare");
    }

    private Object statement(final Object statement, final Class<?> type) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type},
                (proxy, method, arguments) -> listened.call(method, arguments,
                        () -> run(statement, method, arguments)));
    }

    // A statement's call, its SQL through the rules; once H2 has run SQL, the rules are told it ran
    private Object run(final Object statement, final Method method, final Object[] arguments) throws Exception {
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return nothing(method);
        }
        final Object answer = retried(method, statement, given);
        if (method.getName().startsWith("execute")) {
            statements.ran(ListenedCall.sqlOf(given));
        }
        return answer;
    }

    // A statement whose every call does nothing: what a skipped one is, prepared
    private Object doingNothing(final Class<?> type) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> nothing(method));
    }

    // The arguments with a method's SQL, its first argument, rewritten; SKIP if the SQL is skipped
    private Object[] rewritten(final Method method, final Object[] arguments) throws Exception {
        final String sql = ListenedCall.takesSql(method.getName()) ? ListenedCall.sqlOf(arguments) : null;
        if (sql == null) {
            return arguments;
        }
        final String applied = statements.apply(sql);
        return applied == null ? SKIP : with(arguments, applied);
    }

    private Object retried(final Method method, final Object on, final Object[] arguments) throws Exception {
        try {
            return Calls.called(method, on, arguments);
        } catch (Exception rejected) {
            final String sql = ListenedCall.sqlOf(arguments);
            if (sql != null && statements.isNoOpAfterAll(sql)) {
                return makesStatements(method) ? doingNothing(method.getReturnType()) : nothing(method);
            }
            final Object[] again = again(arguments, sql, rejected);
            if (again == null) {
                throw rejected;
            }
            return Calls.called(method, on, again);
        }
    }

    // The arguments with the SQL rewritten by the rules for the error H2 gave; null if none changes it
    private Object[] again(final Object[] arguments, final String sql, final Exception rejected) {
        final String rewritten = sql == null ? null : statements.afterError(Errors.codeOf(rejected), sql);
        return rewritten == null ? null : with(arguments, rewritten);
    }

    private static Object[] with(final Object[] arguments, final String sql) {
        final Object[] changed = Arrays.copyOf(arguments, arguments.length);
        changed[0] = sql;
        return changed;
    }

    // What a statement that did nothing answers: no result set, no rows
    private static Object nothing(final Method method) {
        final Class<?> answer = method.getReturnType();
        if (answer == boolean.class) {
            return false;
        }
        if (answer == int.class) {
            return 0;
        }
        return answer == long.class ? 0L : null;
    }
}
