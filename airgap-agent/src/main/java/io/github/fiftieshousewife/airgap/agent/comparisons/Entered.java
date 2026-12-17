package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The methods of the application's own classes each request the test bench's explorer sends enters, so the explorer
 * can read the rules the code that served it holds from its bytecode, before a failure shows where they are. The
 * classes are rewritten to call {@link #method} as each method starts. As the request ends, its methods are one JSON
 * line in {@code <report>-entered.jsonl}: the request's id, and each method as {@code class.method(descriptor)}, in
 * the order first entered, at most 5,000. Kept only in a start by the test bench. Loaded by the bootstrap class
 * loader, like {@link Gate}.
 */
public final class Entered {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final ThreadLocal<EnteredMethods> ENTERED = ThreadLocal.withInitial(EnteredMethods::new);
    private static final Object WRITING = new Object();
    private static volatile File file;

    private Entered() {
    }

    /**
     * Starts keeping the methods each request enters, for a start by the test bench.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: methods are kept only for {@code test-bench}
     */
    public static void open(final Path report, final String run) {
        file = TestBenchFiles.beside(report, run, "entered");
    }

    /** @param number the method's number, given as its class was rewritten */
    public static void method(final int number) {
        if (file == null || Gate.isDeciding()) {
            return;
        }
        final String request = ServedRequests.currentRequest();
        if (request != null) {
            ENTERED.get().add(request, number);
        }
    }

    /** @param request the id of a request the explorer sent, as it ends on this thread */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    public static void ended(final String request) {
        final File into = file;
        final List<Integer> numbers = ENTERED.get().takeFor(request);
        if (into == null || numbers.isEmpty()) {
            return;
        }
        OWN_WORK.starts();
        try {
            final String line = new Json().field("id", request).array("methods", numbers.stream()
                    .map(MethodNames::get).collect(Collectors.toList())).toString();
            synchronized (WRITING) {
                try (OutputStream out = new FileOutputStream(into, true)) {
                    out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (IOException | RuntimeException unwritable) {
            // The methods the agent can't keep are left out: the explorer reads the failure's frames instead.
        } finally {
            OWN_WORK.ends();
        }
    }
}
