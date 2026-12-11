package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.calls.Errors;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

// A stand-in connection as the application sees it: named as the database it stands in for, its SQL through the
// dialect's rules and again as each error's rules rewrite it, stubs' calls its own, nothing it gives leading to H2's.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 throws is thrown to the application as it is, as a driver would")
final class StandInConnection {

    private static final Object[] SKIP = new Object[0];
    private static final int MOST_RETRIES = 3;

    private final ClassLoader loader;
    private final Dialect dialect;
    private final Statements statements;
    private final BackReferences backs;
    private final StubbedCalls stubbed;
    private ListenedCall listened;
    private DriverName driver = DriverName.NONE;
    private Object self;

    StandInConnection(final ClassLoader loader, final Dialect dialect, final Statements statements) {
        this.loader = loader;
        this.dialect = dialect;
        this.statements = statements;
        this.backs = new BackReferences(loader);
        this.stubbed = new StubbedCalls(loader, dialect.getStubs(), backs);
        this.listened = new ListenedCall(StatementListener.NONE, dialect.getName(), "");
    }

    StandInConnection listeningTo(final StatementListener listener, final String url) {
        this.listened = new ListenedCall(listener, dialect.getName(), url);
        return this;
    }

    StandInConnection drivenBy(final DriverName named) {
        this.driver = named;
        return this;
    }

    Object of(final Object connection) throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.Connection", false, loader);
        self = Proxy.newProxyInstance(loader, new Class<?>[] {type},
                backs.asking(null, (ignoredProxy, method, arguments) -> listened.call(method, arguments,
                        () -> answer(connection, method, arguments))));
        stubbed.madeBy(self);
        return self;
    }

    private Object answer(final Object connection, final Method method, final Object[] arguments) throws Exception {
        final Object call = stubbed.prepared(method, arguments, new StubbedCalls.OnH2(connection, listened));
        if (call != null) {
            return call;
        }
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return Calls.makesStatements(method) ? Calls.doingNothing(loader, method.getReturnType()) : null;
        }
        return made(method, arguments, retried(method, connection, given));
    }

    // What the connection answered, named as the database it stands in for, or a statement passing on the rules
    private Object made(final Method method, final Object[] arguments, final Object answer)
            throws ClassNotFoundException {
        if ("getMetaData".equals(method.getName())) {
            return backs.metadata(new Metadata(dialect, driver).naming(answer, loader), self);
        }
        return Calls.makesStatements(method)
                ? statement(answer, method.getReturnType(), listened.preparedAs(ListenedCall.sqlOf(arguments)))
                : answer;
    }

    private Object statement(final Object statement, final Class<?> type, final ListenedCall own) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type},
                backs.asking(self, (proxy, method, arguments) -> backs.results(method, own.reading(method.getName(),
                        own.call(method, arguments, () -> run(statement, method, arguments))), proxy)));
    }

    // A statement's call, its SQL through the rules; once H2 has run SQL, the rules are told it ran
    private Object run(final Object statement, final Method method, final Object[] arguments) throws Exception {
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return Calls.nothing(method);
        }
        final Object answer = retried(method, statement, given);
        if (method.getName().startsWith("execute")) {
            statements.ran(ListenedCall.sqlOf(given));
        }
        return answer;
    }

    // The arguments with a method's SQL, its first argument, rewritten; SKIP if the SQL is skipped
    private Object[] rewritten(final Method method, final Object[] arguments) throws Exception {
        final String sql = ListenedCall.sqlGiven(method, arguments);
        if (sql == null) {
            return arguments;
        }
        final String applied = Calls.makesStatements(method) ? statements.applyRules(sql) : statements.apply(sql);
        return applied == null ? SKIP : Calls.with(arguments, applied);
    }

    // The call, made scrollable where the dialect says, its SQL tried again for each error whose rules rewrite it, up
    // to MOST_RETRIES times, as one statement may need two errors' rules; the last error if no rule changes it
    private Object retried(final Method method, final Object on, final Object[] arguments) throws Exception {
        Object[] tried = arguments;
        for (int retry = 0;; retry++) {
            try {
                return attempt(method, on, tried);
            } catch (Exception rejected) {
                final String sql = ListenedCall.sqlOf(tried);
                if (isNoOpAfterAll(sql)) {
                    return noOp(method, sql, rejected);
                }
                tried = again(tried, rejected, retry);
            }
        }
    }

    private Object[] again(final Object[] arguments, final Exception rejected, final int retry) throws Exception {
        final String sql = ListenedCall.sqlOf(arguments);
        final String rewritten = sql == null || retry >= MOST_RETRIES ? null
                : statements.afterError(Errors.codeOf(rejected), sql);
        if (rewritten == null) {
            throw rejected;
        }
        return Calls.with(arguments, rewritten);
    }

    private boolean isNoOpAfterAll(final String sql) {
        return sql != null && statements.isNoOpAfterAll(sql);
    }

    private Object attempt(final Method method, final Object on, final Object[] arguments) throws Exception {
        return Calls.scrolls(dialect.isScrollingResults(), method) ? Calls.scrollable(on, method.getName(), arguments)
                : Calls.called(method, on, arguments);
    }

    // A statement that changes nothing as the database is: deferred until it would change something, or nothing
    private Object noOp(final Method method, final String sql, final Exception rejected) {
        return Calls.makesStatements(method)
                ? new DeferredStatement(statements, sql, rejected).of(loader, method.getReturnType())
                : Calls.nothing(method);
    }
}
