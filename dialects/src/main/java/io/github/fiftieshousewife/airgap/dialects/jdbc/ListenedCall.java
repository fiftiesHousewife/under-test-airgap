package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Placeholder;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;

// A call on a stand-in's connection or statement told to its StatementListener if it was given SQL: started before it
// runs, ended after, with the error it was rejected with; and, on a statement prepared with SQL, an execute given none
// that fails told as that SQL failing when run.
final class ListenedCall {

    private final StatementListener listener;
    private final String dialect;
    private final String prepared;

    ListenedCall(final StatementListener listener, final String dialect) {
        this(listener, dialect, null);
    }

    private ListenedCall(final StatementListener listener, final String dialect, final String prepared) {
        this.listener = listener;
        this.dialect = dialect;
        this.prepared = prepared;
    }

    // The same, for a statement prepared with this SQL, or made with none
    ListenedCall preparedAs(final String sql) {
        return new ListenedCall(listener, dialect, sql);
    }

    Object call(final Method method, final Object[] arguments, final Callable<Object> call) throws Exception {
        final String sql = sqlGiven(method, arguments);
        if (sql == null) {
            return prepared == null ? call.call() : ranPrepared(method, call);
        }
        return told(sql, method.getName(), call);
    }

    // Also work the stand-in does to run a statement, such as a stub's rows made by H2: told as that statement, so
    // what the work sends H2 comes between started and ended, never as a statement itself
    Object told(final String sql, final String how, final Callable<Object> call) throws Exception {
        final int entered = listener.started(dialect, sql, how);
        try {
            final Object answer = call.call();
            listener.ended(entered, 0);
            return answer;
        } catch (Exception rejected) {
            listener.ended(entered, Errors.codeOf(rejected));
            throw rejected;
        }
    }

    // A placeholder of the call the stand-in answers itself, set or registered as an out parameter
    void bound(final String sql, final int position, final String setter) {
        listener.bound(dialect, new Placeholder(sql, position, setter));
    }

    // A prepared statement's own call: an execute that fails is told as its SQL failing when run
    private Object ranPrepared(final Method method, final Callable<Object> call) throws Exception {
        try {
            return call.call();
        } catch (Exception failed) {
            if (method.getName().startsWith("execute")) {
                listener.failed(dialect, prepared, Errors.codeOf(failed));
            }
            throw failed;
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
