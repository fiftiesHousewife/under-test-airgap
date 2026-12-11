package io.github.fiftieshousewife.airgap.dialects.recorded;

import io.github.fiftieshousewife.airgap.dialects.calls.Errors;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * What one statement on a stand-in was bound and ran, for a listener that records values: the values set on its
 * placeholders, the SQL each execute ran, and, once one has run, an {@link Execution} told for each set of values it
 * ran with.
 */
public final class StatementValues {

    private static final List<String> RESULTS = Arrays.asList("executeQuery", "getResultSet", "getGeneratedKeys");

    private final Bindings bindings = new Bindings();
    private final Consumer<Execution> told;
    private String ran;
    private List<List<BoundValue>> running = Collections.emptyList();
    private Reading open;

    /** @param told what is told each run, or null to note nothing */
    public StatementValues(final Consumer<Execution> told) {
        this.told = told;
    }

    /**
     * @param method the name of the method called on the statement
     * @param arguments for a setter, the placeholder's position and its value
     * @param sql the SQL the statement runs, if the call runs it: its own, or the one it was prepared with
     */
    public void called(final String method, final Object[] arguments, final String sql) {
        if (endsAResult(method)) {
            endOpen();
        }
        if (told != null) {
            bindings.noted(method, arguments);
        }
        if (isExecute(method)) {
            ran = sql;
            running = told == null ? Collections.emptyList() : bindings.ran(method);
        }
    }

    /**
     * Runs an execute, or any other call, and tells each set of values it ran with: with the rows it changed, or with
     * the error code it failed with, a run whose values reached no row.
     *
     * @param method the name of the method called
     * @param call the method's own call, run here
     * @return what it gave: a count of rows changed, or anything else for none
     * @throws Exception what the call throws
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    public Object executed(final String method, final Callable<Object> call) throws Exception {
        final Object answer;
        try {
            answer = call.call();
        } catch (Exception failed) {
            tellEach(method, ignoredSet -> Execution.builder().updated(-1).failed(Errors.codeOf(failed)));
            throw failed;
        }
        tellEach(method, set -> Execution.builder().updated(updatedBy(answer, set)));
        return answer;
    }

    private void tellEach(final String method, final IntFunction<Execution.ExecutionBuilder> made) {
        if (told == null || !isExecute(method)) {
            return;
        }
        for (int set = 0; set < running.size(); set++) {
            told.accept(made.apply(set).sql(ran).how(method).values(running.get(set)).build());
        }
        running = Collections.emptyList();
    }

    /**
     * @param made the method that gave the result
     * @param answer what it gave: a result set, or anything else, passed through
     * @param told what is told when the result ends, or null to read nothing
     * @return the result read, as from the SQL the statement last ran
     */
    public Reading reading(final String made, final Object answer, final Consumer<ResultRead> told) {
        if (!RESULTS.contains(made)) {
            return Reading.unread(answer);
        }
        if (open == null || open.getResults() != answer) {
            endOpen();
            open = new Reading(answer, ResultRead.builder().sql(ran).made(made).build(), told);
        }
        return open;
    }

    // A result the application left open ends when its statement closes, runs again or moves to its next result
    private void endOpen() {
        if (open != null) {
            open.closed();
            open = null;
        }
    }

    // The rows a run changed: the count an execute returned, or a batch's count for the set; -1 where it returned none
    private static long updatedBy(final Object answer, final int set) {
        if (answer instanceof int[]) {
            return ((int[]) answer)[set];
        }
        if (answer instanceof long[]) {
            return ((long[]) answer)[set];
        }
        return answer instanceof Number ? ((Number) answer).longValue() : -1;
    }

    private static boolean endsAResult(final String method) {
        return isExecute(method) || "close".equals(method) || method.startsWith("getMoreResults");
    }

    private static boolean isExecute(final String method) {
        return method.startsWith("execute");
    }
}
