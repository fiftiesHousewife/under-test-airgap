package io.github.fiftieshousewife.airgap.dialects;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;

// A stand-in connection as the application sees it: its metadata names the database it stands in for, when the
// dialect gives one, so tools that write SQL for the database they find write that database's; and every statement,
// given to the connection or to a statement it made, passes through Statements first, a skipped one doing nothing,
// one H2 rejects tried once more as the rules for that error rewrite it; a statement skipped as it is prepared is
// one that does nothing when run. Built with the JDBC interfaces of the application's class loader.
final class StandInConnection {

    private static final Object[] SKIP = new Object[0];

    private StandInConnection() {
    }

    static Object of(final Object connection, final ClassLoader loader, final Dialect dialect,
            final Statements statements) throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.Connection", false, loader);
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> {
            final Object[] given = rewritten(method, arguments, statements);
            if (given == SKIP) {
                return makesStatements(method) ? doingNothing(method.getReturnType(), loader) : null;
            }
            final Object answer = retried(method, connection, given, statements);
            if ("getMetaData".equals(method.getName()) && dialect.getProduct() != null) {
                return Metadata.naming(dialect.getProduct(), answer, method.getReturnType(), loader);
            }
            return makesStatements(method) ? statement(answer, method.getReturnType(), loader, statements) : answer;
        });
    }

    private static boolean makesStatements(final Method method) {
        return method.getName().startsWith("createStatement") || method.getName().startsWith("prepare");
    }

    private static Object statement(final Object statement, final Class<?> type, final ClassLoader loader,
            final Statements statements) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> {
            final Object[] given = rewritten(method, arguments, statements);
            return given == SKIP ? nothing(method) : retried(method, statement, given, statements);
        });
    }

    // A statement whose every call does nothing: what a skipped one is, prepared
    private static Object doingNothing(final Class<?> type, final ClassLoader loader) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> nothing(method));
    }

    // The arguments with a method's SQL, its first argument, rewritten; SKIP if the SQL is skipped
    private static Object[] rewritten(final Method method, final Object[] arguments, final Statements statements)
            throws Exception {
        if (!takesSql(method, arguments)) {
            return arguments;
        }
        final String sql = statements.apply((String) arguments[0]);
        return sql == null ? SKIP : with(arguments, sql);
    }

    private static boolean takesSql(final Method method, final Object[] arguments) {
        final String name = method.getName();
        return arguments != null && arguments.length > 0 && arguments[0] instanceof String
                && (name.startsWith("execute") || name.startsWith("prepare") || "addBatch".equals(name)
                        || "nativeSQL".equals(name));
    }

    private static Object retried(final Method method, final Object on, final Object[] arguments,
            final Statements statements) throws Exception {
        try {
            return Calls.called(method, on, arguments);
        } catch (Exception rejected) {
            if (arguments != null && arguments.length > 0 && arguments[0] instanceof String
                    && statements.isNoOpAfterAll((String) arguments[0])) {
                return makesStatements(method) ? doingNothing(method.getReturnType(), on.getClass().getClassLoader())
                        : nothing(method);
            }
            final String again = arguments != null && arguments.length > 0 && arguments[0] instanceof String
                    ? statements.afterError(Errors.codeOf(rejected), (String) arguments[0]) : null;
            if (again == null) {
                throw rejected;
            }
            return Calls.called(method, on, with(arguments, again));
        }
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
