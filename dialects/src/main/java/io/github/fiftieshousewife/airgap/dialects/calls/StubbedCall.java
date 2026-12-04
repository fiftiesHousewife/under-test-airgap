package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/** A stubbed procedure's call as the application's callable statement, answered by the first case it matches. */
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
    private final OutParameters outs;
    private StubCase answered;
    private Iterator<Answer> answers = Collections.emptyIterator();
    private Object current;
    private boolean closed;

    private interface Step {
        Object take(Object[] arguments) throws Exception;
    }

    /** A call answered by the stub's cases, its rows and errors made by the stand-in's database. */
    public StubbedCall(final Stub stub, final CallText call, final StubbedDatabase database) {
        this.stub = stub;
        this.call = call;
        this.database = database;
        this.outs = new OutParameters(stub, call, given);
        addRunningSteps();
        addStatementLifeSteps();
    }

    private void addRunningSteps() {
        steps.put("wasNull", arguments -> outs.wasNull());
        steps.put("execute", arguments -> runMatchingCase() != null);
        steps.put("executeQuery", arguments -> resultOf(runMatchingCase()));
        steps.put("executeUpdate", arguments -> {
            runMatchingCase();
            return 0;
        });
        steps.put("getResultSet", arguments -> current);
        steps.put("getUpdateCount", arguments -> -1);
        steps.put("getMoreResults", arguments -> {
            if (arguments.length == 0 || !Integer.valueOf(KEEP_CURRENT_RESULT).equals(arguments[0])) {
                closeCurrent();
            }
            return nextAnswersRows() != null;
        });
    }

    private void addStatementLifeSteps() {
        steps.put("clearParameters", arguments -> {
            given.clear();
            return null;
        });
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
     * @param returns the type it returns
     * @param arguments its arguments
     * @return what it returns
     * @throws Exception what the stub's answer throws, or what a driver lacking the feature throws
     */
    public Object answer(final String method, final Class<?> returns, final Object[] arguments) throws Exception {
        final Object[] passed = arguments == null ? new Object[0] : arguments;
        if (method.startsWith("set")) {
            return passed.length >= 2 ? set(method, passed) : null;
        }
        final Step step = steps.get(method);
        return step != null ? step.take(passed) : readOutParameter(method, returns, passed);
    }

    private Object readOutParameter(final String method, final Class<?> returns, final Object[] arguments)
            throws Exception {
        if (canReadOutParameter(method, arguments)) {
            final Answer cursor = outs.cursor(arguments[0], answered);
            return cursor == null ? outs.get(arguments[0], returns, answered) : database.query(RowsSql.of(cursor));
        }
        throw database.unsupported("a call stubbed for " + stub.getProcedure() + " answers no " + method);
    }

    private boolean canReadOutParameter(final String method, final Object[] arguments) {
        return method.startsWith("get") && arguments.length >= 1 && answered != null;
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

    private Object resultOf(final Object rows) throws Exception {
        if (rows == null) {
            throw database.error(0, "airgap: the stub for " + stub.getProcedure() + " answers this call with no rows");
        }
        return rows;
    }

    private Object runMatchingCase() throws Exception {
        closeCurrent();
        answered = stub.caseFor(call.values(stub.getParameters(), given));
        if (answered == null) {
            throw database.error(0, "airgap: no case of the stub for " + stub.getProcedure() + " answers this call;"
                    + " add one to testing/airgap-procedures/ whose when its values match, or one with no when");
        }
        answers = answered.getAnswers().stream().filter(answer -> answer.getInto() == null).iterator();
        return nextAnswersRows();
    }

    private Object nextAnswersRows() throws Exception {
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
