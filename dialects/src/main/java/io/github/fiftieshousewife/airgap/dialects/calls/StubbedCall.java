package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * A call to a stubbed procedure, as the application's callable statement answers it: each value the application sets
 * is kept, by position and by name; run, it is answered by the stub's first case whose values the call's in parameters
 * match (a literal in the call counting as set), its answers read in turn through the result set and
 * {@code getMoreResults}, which closes the result before unless told to keep it: rows, made by H2, or an error,
 * thrown as the database's. A call no case answers fails, naming
 * the procedure, as a call that reached no database would. Its other methods do what a statement that has run does,
 * and one it can't answer throws, as a driver lacking the feature does.
 */
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "IMPROPER_UNICODE"},
        justification = "What the stand-in's database throws is thrown to the application as it is; a parameter's"
                + " name is matched in any case, as the database matches it")
public final class StubbedCall {

    private static final int KEEP_CURRENT_RESULT = 2;

    private final Stub stub;
    private final CallText call;
    private final StubbedDatabase database;
    private final Map<Object, Object> given = new HashMap<>();
    private final Map<String, Step> steps = new HashMap<>();
    private Iterator<Answer> answers = Collections.emptyIterator();
    private Object current;
    private boolean closed;

    // One of the statement's methods, given its arguments
    private interface Step {
        Object take(Object[] arguments) throws Exception;
    }

    /**
     * @param stub the procedure's stub
     * @param call the call as the application wrote it
     * @param database the stand-in's database, which makes rows and exceptions
     */
    public StubbedCall(final Stub stub, final CallText call, final StubbedDatabase database) {
        this.stub = stub;
        this.call = call;
        this.database = database;
        steps.put("execute", arguments -> run() != null);
        steps.put("executeQuery", arguments -> resultOf(run()));
        steps.put("executeUpdate", arguments -> {
            run();
            return 0;
        });
        steps.put("getResultSet", arguments -> current);
        steps.put("getUpdateCount", arguments -> -1);
        steps.put("getMoreResults", arguments -> {
            if (arguments.length == 0 || !Integer.valueOf(KEEP_CURRENT_RESULT).equals(arguments[0])) {
                closeCurrent();
            }
            return next() != null;
        });
        steps.put("clearParameters", arguments -> clear());
        steps.put("close", arguments -> {
            closeCurrent();
            return closed = true;
        });
        steps.put("isClosed", arguments -> closed);
        steps.put("getWarnings", arguments -> null);
        steps.put("clearWarnings", arguments -> null);
        steps.put("registerOutParameter", arguments -> null);
    }

    /**
     * @param method the name of the callable statement's method called
     * @param arguments its arguments
     * @return what it returns
     * @throws Exception what the stub's answer throws, or what a driver lacking the feature throws
     */
    public Object answer(final String method, final Object[] arguments) throws Exception {
        final Object[] passed = arguments == null ? new Object[0] : arguments;
        if (method.startsWith("set")) {
            return passed.length >= 2 ? set(method, passed) : null;
        }
        final Step step = steps.get(method);
        if (step == null) {
            throw database.unsupported("a call stubbed for " + stub.getProcedure() + " answers no " + method);
        }
        return step.take(passed);
    }

    private Object set(final String method, final Object[] arguments) {
        final Object key = arguments[0] instanceof String
                ? ((String) arguments[0]).replaceFirst("^@", "").toLowerCase(Locale.ROOT) : arguments[0];
        given.put(key, "setNull".equals(method) ? null : arguments[1]);
        return null;
    }

    private void closeCurrent() throws Exception {
        if (current != null) {
            database.close(current);
        }
    }

    private Object clear() {
        given.clear();
        return null;
    }

    private Object resultOf(final Object rows) throws Exception {
        if (rows == null) {
            throw database.error(0, "airgap: the stub for " + stub.getProcedure() + " answers this call with no rows");
        }
        return rows;
    }

    // Answers the call with the case its values match: its first answer's rows, or null if it has none
    private Object run() throws Exception {
        closeCurrent();
        final StubCase answering = stub.caseFor(call.values(stub.getParameters(), given));
        if (answering == null) {
            throw database.error(0, "airgap: no case of the stub for " + stub.getProcedure() + " answers this call;"
                    + " add one to testing/airgap-procedures/ whose when its values match, or one with no when");
        }
        answers = answering.getAnswers().iterator();
        return next();
    }

    // The next answer's rows; null if there are no more; its error thrown, if it is one
    private Object next() throws Exception {
        current = null;
        if (!answers.hasNext()) {
            return null;
        }
        final Answer answer = answers.next();
        if (answer.isError()) {
            throw database.error(answer.getErrorCode(), answer.getErrorMessage());
        }
        current = database.query(RowsSql.of(answer));
        return current;
    }
}
