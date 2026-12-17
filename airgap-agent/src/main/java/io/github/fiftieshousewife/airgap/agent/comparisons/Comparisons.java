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
 * The comparisons the application's own code makes while it serves a request the test bench's explorer sent,
 * so the explorer can read the rules a request's values must meet that only the code holds. The application's classes
 * are rewritten to call these probes at each comparison; each comparison is one JSON line in
 * {@code <report>-comparisons.jsonl}: the request's id, where it was, what compared, the name the value was read by,
 * the values compared, the items or constants a value was looked for among, the relation a jump tests, and the
 * outcome. Kept only in a start by the test bench. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class Comparisons {

    private static final ThreadLocal<Compared> COMPARED = ThreadLocal.withInitial(Compared::new);
    private static final ThreadLocal<Pending> PENDING = ThreadLocal.withInitial(Pending::new);
    private static volatile File file;

    private Comparisons() {
    }

    /**
     * Starts keeping comparisons, for a start by the test bench.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: comparisons are kept only for {@code test-bench}
     */
    public static void open(final Path report, final String run) {
        file = TestBenchFiles.beside(report, run, "comparisons");
    }

    /** @return whether comparisons are kept in this JVM, so the classes are worth rewriting */
    public static boolean isOpen() {
        return file != null;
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
        if (takes(place)) {
            final List<String> among = Shown.among(left);
            PENDING.get().opened(place, Lines.of(place, Arrays.asList(Shown.of(left), Shown.of(right)),
                    among.isEmpty() ? Shown.among(right) : among));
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
        if (array instanceof Object[] && takes(place)) {
            final int length = ((Object[]) array).length;
            kept(place, Arrays.asList(String.valueOf(index), String.valueOf(length)), index >= 0 && index < length);
        }
    }

    /** @param id the request that ended on this thread: each comparing call still open in it threw */
    public static void ended(final String id) {
        if (file != null) {
            write(PENDING.get().ended());
        }
    }

    private static void jumped(final int place, final List<String> values, final int sign) {
        if (takes(place)) {
            kept(place, values, Relations.holds(Places.get(place).getRelation(), sign));
        }
    }

    private static void kept(final int place, final List<String> values, final boolean outcome) {
        final String line = Lines.of(place, values, null).field("outcome", String.valueOf(outcome)).toString();
        write(Collections.singletonList(line));
    }

    private static void closed(final int place, final String outcome) {
        if (file != null && !Gate.isDeciding()) {
            write(PENDING.get().returned(place, outcome));
        }
    }

    private static boolean takes(final int place) {
        final String request = file == null || Gate.isDeciding() ? null : ServedRequests.currentRequest();
        return request != null && COMPARED.get().takes(request, place);
    }

    private static void write(final List<String> lines) {
        if (!lines.isEmpty()) {
            Lines.append(file, lines);
        }
    }
}
