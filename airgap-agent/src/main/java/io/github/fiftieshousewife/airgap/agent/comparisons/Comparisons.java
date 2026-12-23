package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The comparisons the application's own code makes while it serves a request the test bench's explorer sent, so the
 * explorer can read the rules a request's values must meet that only the code holds. The application's classes are
 * rewritten to call these probes at each comparison. Each comparison and each call in them is written once, as its
 * class is rewritten, to {@code <report>-comparison-places.jsonl}; each request's comparisons are lines of {@code
 * <report>-comparisons/<id>.jsonl}, which appears once the request ends: the comparison's number, the method and the
 * call in it that led to the comparison's method, the outcome, and the values compared, with the items or constants a
 * value was looked for among, where the explorer listed the place, or listed none for the request. Kept only in a start
 * by the test bench. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class Comparisons {

    private static final ThreadLocal<Kept> KEPT = ThreadLocal.withInitial(Kept::new);
    private static final ThreadLocal<Pending> PENDING = ThreadLocal.withInitial(Pending::new);
    private static volatile boolean keeping;

    private Comparisons() {
    }

    /**
     * Starts keeping comparisons, for a start by the test bench.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: comparisons are kept only for {@code test-bench}
     */
    public static void open(final Path report, final String run) {
        final File table = TestBenchFiles.beside(report, run, "comparison-places");
        if (table != null) {
            PlaceTable.open(table);
            final String name = table.getName().replace("comparison-places.jsonl", "comparisons");
            RequestFiles.open(table.toPath().resolveSibling(name));
            keeping = true;
        }
    }

    /** @return whether comparisons are kept in this JVM, so the classes are worth rewriting */
    public static boolean isOpen() {
        return keeping;
    }

    /**
     * Before a call that compares two values, such as {@code equals}, {@code contains} or {@code Enum.valueOf}: the
     * line is kept until the call returns with its outcome.
     *
     * @param left the object called on, or the first argument of a static method
     * @param right the argument
     * @param place the comparison's number, given as its class was rewritten
     */
    public static void objects(final Object left, final Object right, final int place) {
        if (takes()) {
            PENDING.get().opened(place, KEPT.get().keepsValuesAt(place) ? withValues(place, left, right)
                    : new OutcomeLine(place, null, null));
        }
    }

    /** After a comparing call that returned a boolean, as {@code equals} and {@code isAfter} do. */
    public static void returned(final int result, final int place) {
        closed(place, String.valueOf(result != 0));
    }

    /** After a comparing call that returned an ordering, as {@code compareTo} does: its sign is the outcome. */
    public static void ordered(final int result, final int place) {
        closed(place, String.valueOf(Integer.signum(result)));
    }

    /** After {@code Enum.valueOf} returned the constant it found. */
    public static void found(final Object result, final int place) {
        closed(place, result == null ? "false" : "found");
    }

    /** Before a jump on two whole numbers: {@code if (type != 2)}, {@code if (count < 12)}. */
    public static void ints(final int left, final int right, final int place) {
        jumped(place, Arrays.asList(String.valueOf(left), String.valueOf(right)), Integer.compare(left, right));
    }

    /** Before a jump on one whole number against zero: {@code if (days % term == 0)}. */
    public static void zero(final int value, final int place) {
        jumped(place, Arrays.asList(String.valueOf(value), "0"), Integer.signum(value));
    }

    /** Before a jump on a boolean a getter or field returned: {@code if (request.isActive())}. */
    public static void branch(final int value, final int place) {
        jumped(place, Collections.singletonList(String.valueOf(value != 0)), value == 0 ? 0 : 1);
    }

    /** Before a null check: {@code if (clientId == null)}. */
    public static void nulls(final Object value, final int place) {
        jumped(place, Collections.singletonList(Shown.of(value)), value == null ? 0 : 1);
    }

    /** Before an array's item is read by its place: {@code Entity.values()[entity]}. */
    public static void index(final Object array, final int index, final int place) {
        if (array instanceof Object[] && takes()) {
            final int length = ((Object[]) array).length;
            noted(place, Arrays.asList(String.valueOf(index), String.valueOf(length)), index >= 0 && index < length);
        }
    }

    /** @param id the request that ended on this thread: each comparing call still open in it threw */
    public static void ended(final String id) {
        if (keeping) {
            KEPT.get().ended(id, PENDING.get().ended());
            CallChain.emptied();
        }
    }

    private static OutcomeLine withValues(final int place, final Object left, final Object right) {
        final List<String> among = Shown.among(left);
        return new OutcomeLine(place, Arrays.asList(Shown.of(left), Shown.of(right)),
                among.isEmpty() ? Shown.among(right) : among);
    }

    private static void jumped(final int place, final List<String> values, final int sign) {
        if (takes()) {
            noted(place, values, Relations.holds(Places.get(place).getRelation(), sign));
        }
    }

    private static void noted(final int place, final List<String> values, final boolean outcome) {
        final List<String> shown = KEPT.get().keepsValuesAt(place) ? values : null;
        final String line = new OutcomeLine(place, shown, Collections.emptyList()).with(String.valueOf(outcome));
        KEPT.get().add(Collections.singletonList(line));
    }

    private static void closed(final int place, final String outcome) {
        if (keeping && !Gate.isDeciding()) {
            KEPT.get().add(PENDING.get().returned(place, outcome));
        }
    }

    private static boolean takes() {
        final String request = !keeping || Gate.isDeciding() ? null : ServedRequests.currentRequest();
        return request != null && KEPT.get().takes(request);
    }
}
