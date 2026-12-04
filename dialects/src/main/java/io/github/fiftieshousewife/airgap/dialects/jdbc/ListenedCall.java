package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;

// A call on a stand-in's connection or statement told to its StatementListener if it was given SQL, and only then:
// started before it runs, ended after, with the error it was rejected with.
final class ListenedCall {

    private final StatementListener listener;
    private final String dialect;

    ListenedCall(final StatementListener listener, final String dialect) {
        this.listener = listener;
        this.dialect = dialect;
    }

    Object call(final Method method, final Object[] arguments, final Callable<Object> call) throws Exception {
        final String sql = sqlGiven(method, arguments);
        if (sql == null) {
            return call.call();
        }
        final int entered = listener.started(dialect, sql, method.getName());
        try {
            final Object answer = call.call();
            listener.ended(entered, 0);
            return answer;
        } catch (Exception rejected) {
            listener.ended(entered, Errors.codeOf(rejected));
            throw rejected;
        }
    }

    // The SQL a method that takes SQL was given; null for any other method
    static String sqlGiven(final Method method, final Object[] arguments) {
        return takesSql(method.getName()) ? sqlOf(arguments) : null;
    }

    private static boolean takesSql(final String name) {
        return name.startsWith("execute") || name.startsWith("prepare") || "addBatch".equals(name)
                || "nativeSQL".equals(name);
    }

    // The SQL a call was given, its first argument; null if it was given none
    static String sqlOf(final Object[] arguments) {
        return arguments != null && arguments.length > 0 && arguments[0] instanceof String ? (String) arguments[0]
                : null;
    }
}
