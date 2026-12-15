package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Placeholder;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.calls.Errors;
import io.github.fiftieshousewife.airgap.dialects.data.ForeignKeys;
import io.github.fiftieshousewife.airgap.dialects.data.Transaction;
import io.github.fiftieshousewife.airgap.dialects.recorded.Reading;
import io.github.fiftieshousewife.airgap.dialects.recorded.StatementValues;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;

// A call on a stand-in's connection or statement told to its StatementListener if it was given SQL: started before it
// runs, ended after, with the error it was rejected with; and, on a statement prepared with SQL, an execute given none
// that fails told as that SQL failing when run; to one that records values, values bound and read (see Reading).
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 throws is thrown to the application as it is, as a driver would")
@SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
final class ListenedCall {

    private final StatementListener listener;
    private final String dialect;
    private final String database;
    private final String prepared;
    private final Transaction transaction;
    private final boolean onStatement;
    private final StatementValues values;

    // database: the H2 URL of the database it is on
    ListenedCall(final StatementListener listener, final String dialect, final String database) {
        this.listener = listener;
        this.dialect = dialect;
        this.database = database;
        this.prepared = null;
        this.transaction = new Transaction();
        this.onStatement = false;
        this.values = new StatementValues(null);
    }

    private ListenedCall(final ListenedCall on, final String prepared) {
        this.listener = on.listener;
        this.dialect = on.dialect;
        this.database = on.database;
        this.prepared = prepared;
        this.transaction = on.transaction;
        this.onStatement = true;
        this.values = new StatementValues(listener.recordsValues() ? run -> listener.executed(dialect, run) : null);
    }

    // The same, for a statement prepared with this SQL, or made with none
    ListenedCall preparedAs(final String sql) {
        return new ListenedCall(this, sql);
    }

    Object call(final Method method, final Object[] arguments, final Callable<Object> call) throws Exception {
        final String sql = sqlGiven(method, arguments);
        final String runs = sql == null ? prepared : sql;
        ranIfExecuted(method, runs);
        values.called(method.getName(), arguments, runs);
        return values.executed(method.getName(), () -> sql == null ? called(method, arguments, call)
                : told(sql, method.getName(), call));
    }

    private Object called(final Method method, final Object[] arguments, final Callable<Object> call) throws Exception {
        return prepared == null ? ended(method, arguments, call) : ranPrepared(method, call);
    }

    Reading reading(final String made, final Object answer) {
        return values.reading(made, answer, listener.recordsValues() ? read -> listener.read(dialect, read) : null);
    }

    // A connection's own call, once it has run: one that ends the transaction has its tables written out again
    private Object ended(final Method method, final Object[] arguments, final Callable<Object> call) throws Exception {
        final Object answer = call.call();
        if (!onStatement) {
            TableData.markedAgain(transaction.called(method.getName(), arguments));
        }
        return answer;
    }

    String getDatabase() {
        return database;
    }

    StatementListener getListener() {
        return listener;
    }

    Transaction getTransaction() {
        return transaction;
    }

    // Also the stand-in's own work for a statement, such as a stub's rows made by H2: told as that statement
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

    // An execute, or a statement added to a batch, told to the started copies, the foreign keys and the tables' data;
    // a prepare isn't, as a statement prepared may run after a restore, or never
    private void ranIfExecuted(final Method method, final String sql) {
        if (sql != null && (method.getName().startsWith("execute") || "addBatch".equals(method.getName()))) {
            StartedCopies.ran(sql);
            ForeignKeys.ran(sql);
            TableData.ran(sql, this);
            TableData.markedAgain(transaction.called(Transaction.endedBy(sql)));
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
