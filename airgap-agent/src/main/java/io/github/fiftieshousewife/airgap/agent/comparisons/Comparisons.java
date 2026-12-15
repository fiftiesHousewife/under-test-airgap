package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agent.LocalStartFiles;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * The comparisons the application's own code makes while it serves a request the local-start loop's explorer sent,
 * so the explorer can read the rules a request's values must meet that only the code holds. The application's classes
 * are rewritten to call these probes before each comparison; each comparison is one JSON line in
 * {@code <report>-comparisons.jsonl}: the request's id, where it was, what compared, the name the value was read by,
 * the values compared, and the items or constants a value was looked for among. Kept only in a start by the
 * local-start loop. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class Comparisons {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final ThreadLocal<Compared> COMPARED = ThreadLocal.withInitial(Compared::new);
    private static final Object WRITING = new Object();
    private static volatile File file;

    private Comparisons() {
    }

    /**
     * Starts keeping comparisons, for a start by the local-start loop.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: comparisons are kept only for {@code local-start}
     */
    public static void open(final Path report, final String run) {
        file = LocalStartFiles.beside(report, run, "comparisons");
    }

    /** @return whether comparisons are kept in this JVM, so the classes are worth rewriting */
    public static boolean isOpen() {
        return file != null;
    }

    /**
     * Before a call that compares two values, such as {@code equals}, {@code contains} or {@code Enum.valueOf}.
     *
     * @param left the object called on, or the first argument of a static method
     * @param right the argument
     * @param place the comparison's number, given as its class was rewritten
     */
    public static void objects(final Object left, final Object right, final int place) {
        if (takes(place)) {
            final List<String> among = Shown.among(left);
            write(place, Arrays.asList(Shown.of(left), Shown.of(right)), among.isEmpty() ? Shown.among(right) : among);
        }
    }

    /** Before two whole numbers are compared: {@code if (type != 2)}, {@code if (count < 12)}. */
    public static void ints(final int left, final int right, final int place) {
        if (takes(place)) {
            write(place, Arrays.asList(String.valueOf(left), String.valueOf(right)), null);
        }
    }

    /** Before a branch on a boolean a getter returned: {@code if (request.isActive())}. */
    public static void branch(final int value, final int place) {
        if (takes(place)) {
            write(place, Arrays.asList(String.valueOf(value != 0)), null);
        }
    }

    /** Before an array's item is read by its place: {@code Entity.values()[entity]}. */
    public static void index(final Object array, final int index, final int place) {
        if (array instanceof Object[] && takes(place)) {
            write(place, Arrays.asList(String.valueOf(index), String.valueOf(((Object[]) array).length)), null);
        }
    }

    private static boolean takes(final int place) {
        final String request = file == null || Gate.isDeciding() ? null : ServedRequests.currentRequest();
        return request != null && COMPARED.get().takes(request, place);
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    private static void write(final int number, final List<String> values, final List<String> among) {
        final File into = file;
        OWN_WORK.starts();
        try {
            final Place place = Places.get(number);
            final String line = new Json().field("id", ServedRequests.currentRequest()).field("at", place.getAt())
                    .field("kind", place.getKind()).field("read", place.getRead()).array("values", values)
                    .array("among", among).toString();
            synchronized (WRITING) {
                try (OutputStream out = new FileOutputStream(into, true)) {
                    out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (IOException | RuntimeException unwritable) {
            // A comparison the agent can't keep is left out: the explorer still has the response and its exception.
        } finally {
            OWN_WORK.ends();
        }
    }
}
