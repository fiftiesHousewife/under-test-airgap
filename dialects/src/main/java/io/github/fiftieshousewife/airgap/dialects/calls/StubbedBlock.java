package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A block of stubbed calls as the application's statement: a value set at an index goes to the call holding that
 * placeholder, at its own index there, and running the block runs each call's stub in order, as Oracle runs the block.
 * A block returns no rows, so it answers as a statement that ran and returned none.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What the stand-in's database throws is thrown to the application as it is")
public final class StubbedBlock {

    private final CallBlock block;
    private final List<StubbedCall> calls;
    private final StubbedDatabase database;
    private final Map<String, Step> steps = new HashMap<>();
    private boolean closed;

    private interface Step {
        Object take() throws Exception;
    }

    /**
     * @param block the block's calls
     * @param stubs the stub of each call, in order
     * @param database the stand-in's database, which makes each stub's rows
     */
    public StubbedBlock(final CallBlock block, final List<Stub> stubs, final StubbedDatabase database) {
        this.block = block;
        this.database = database;
        this.calls = new ArrayList<>();
        for (int each = 0; each < stubs.size(); each++) {
            calls.add(new StubbedCall(stubs.get(each), block.getCalls().get(each), database));
        }
        addRunningSteps();
        addStatementSteps();
    }

    private void addRunningSteps() {
        steps.put("execute", () -> {
            runEach();
            return false;
        });
        steps.put("executeUpdate", () -> runEach());
        steps.put("executeLargeUpdate", () -> (long) runEach());
    }

    private void addStatementSteps() {
        steps.put("clearParameters", () -> toEach("clearParameters"));
        steps.put("close", () -> {
            toEach("close");
            return closed = true;
        });
        steps.put("isClosed", () -> closed);
        steps.put("getUpdateCount", () -> -1);
        steps.put("getMoreResults", () -> false);
        steps.put("getResultSet", () -> null);
        steps.put("getWarnings", () -> null);
        steps.put("clearWarnings", () -> null);
    }

    /**
     * @param method the name of the statement's method called
     * @param arguments the arguments it was called with, or {@code null} for none
     * @return what it returns
     * @throws Exception what a call's stub throws, or what a driver lacking the feature throws
     */
    public Object answer(final String method, final Object[] arguments) throws Exception {
        if (isSetByIndex(method, arguments)) {
            return set(method, (Integer) arguments[0], arguments);
        }
        final Step step = steps.get(method);
        if (step == null) {
            throw database.unsupported("a block of calls answers no " + method);
        }
        return step.take();
    }

    private static boolean isSetByIndex(final String method, final Object[] arguments) {
        return method.startsWith("set") && arguments != null && arguments.length >= 2
                && arguments[0] instanceof Integer;
    }

    // The value goes to the call whose placeholders hold the index, at its own index there
    private Object set(final String method, final int index, final Object[] passed) throws Exception {
        int call = calls.size() - 1;
        while (call > 0 && block.placeholdersBefore(call) >= index) {
            call--;
        }
        final Object[] own = passed.clone();
        own[0] = index - block.placeholdersBefore(call);
        return calls.get(call).answer(method, Void.TYPE, own);
    }

    // Runs each call's stub in order; the block's update count, 0, as Oracle's for a block
    private Integer runEach() throws Exception {
        toEach("executeUpdate");
        return 0;
    }

    private Object toEach(final String method) throws Exception {
        for (final StubbedCall call : calls) {
            call.answer(method, Void.TYPE, null);
        }
        return null;
    }
}
