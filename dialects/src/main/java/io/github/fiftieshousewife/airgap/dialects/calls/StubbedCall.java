package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.Callable;

/** A stubbed procedure's call as the application's callable statement, answered by the first case it matches. */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What the stand-in's database throws is thrown to the application as it is")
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

    // A call answered by the stub's cases, its rows and errors made by the stand-in's database.
    public StubbedCall(final Stub stub, final CallText call, final StubbedDatabase database) {
        this.stub = stub;
        this.call = call;
        this.database = database;
        this.outs = new OutParameters(stub, call, given);
        addRunningSteps();
        addStatementLifeSteps();
    }

    private void addRunningSteps() {
        takingNothing("wasNull", () -> outs.wasNull());
        takingNothing("execute", () -> runMatchingCase() != null);
        takingNothing("executeQuery", () -> resultOf(runMatchingCase()));
        takingNothing("executeUpdate", () -> {
            runMatchingCase();
            return 0;
        });
        takingNothing("getResultSet", () -> current);
        takingNothing("getUpdateCount", () -> -1);
        steps.put("getMoreResults", arguments -> {
            if (arguments.length == 0 || !Integer.valueOf(KEEP_CURRENT_RESULT).equals(arguments[0])) {
                closeCurrent();
            }
            return nextAnswersRows() != null;
        });
    }

    private void takingNothing(final String method, final Callable<Object> step) {
        steps.put(method, ignoredArguments -> step.call());
    }

    private void addStatementLifeSteps() {
        takingNothing("clearParameters", () -> {
            given.clear();
            return null;
        });
        takingNothing("close", () -> {
            closeCurrent();
            return closed = true;
        });
        takingNothing("isClosed", () -> closed);
        takingNothing("getWarnings", () -> null);
        takingNothing("clearWarnings", () -> null);
        steps.put("registerOutParameter", arguments -> database.bound(arguments[0], "registerOutParameter"));
    }

    /**
     * Returns what the callable statement's method of that name returns, as the type it returns, for the arguments it
     * was called with, or {@code null} for none; throws what the stub's answer throws, or a driver lacking the feature.
     */
    public Object answer(final String method, final Class<?> returns, final Object[] arguments) throws Exception {
        final Object[] passed = arguments == null ? new Object[0] : arguments;
        if (method.startsWith("set")) {
            return passed.length >= 2 ? set(method, passed[0], passed[1]) : null;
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

    private Object set(final String method, final Object parameter, final Object value) {
        final Object key = parameter instanceof String ? CallText.plainName((String) parameter) : parameter;
        given.put(key, "setNull".equals(method) ? null : value);
        return database.bound(parameter, method);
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
            throw database.error(0, stub.unanswered());
        }
        answers = answered.getAnswers().stream().filter(answer -> answer.getInto() == null).iterator();
        return nextAnswersRows();
    }

    private Object nextAnswersRows() throws Exception {
        current = null;
        if (answers.hasNext()) {
            current = rowsOf(answers.next());
        }
        return current;
    }

    private Object rowsOf(final Answer answer) throws Exception {
        if (answer.isError()) {
            throw database.error(answer.getErrorCode(), answer.getErrorMessage());
        }
        return database.query(RowsSql.of(answer));
    }
}
