package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.io.Closeable;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Creates run through their handlers' graphs, as often as asked, over one index of the application's classes and one
 * connection to its stand-in database (see GraphRun#open). Each run makes its creates' rows again, first through their
 * makers, and logs the chains of the creates it ran.
 */
public final class GraphSession implements Closeable {

    private final List<AutoCloseable> held;
    private final GraphCreates creates;
    private final Consumer<Map<String, Object>> log;

    GraphSession(final List<AutoCloseable> held, final GraphCreates creates, final Consumer<Map<String, Object>> log) {
        this.held = held;
        this.creates = creates;
        this.log = log;
    }

    /**
     * @param asked the creates to run, by their routes, each with the rows it needs made first
     * @return how each ended, by its route; each one's chain is logged
     */
    public Map<String, Next> run(final List<String> asked) {
        final Map<String, Next> ended = creates.run(asked);
        final Map<String, List<String>> chains = new LinkedHashMap<>(creates.chains());
        chains.keySet().retainAll(asked);
        log.accept(Collections.singletonMap("chains", chains));
        return ended;
    }

    @Override
    public void close() throws IOException {
        closeAll(held);
    }

    // Closes each, the last opened first, and throws the first failure once all are tried
    static void closeAll(final List<AutoCloseable> held) throws IOException {
        final List<Exception> failed = failures(held);
        if (!failed.isEmpty()) {
            throw new IOException(failed.get(0));
        }
    }

    // Closes each, the last opened first, and lists what failed, as a session that failed to open is closed
    static List<Exception> failures(final List<AutoCloseable> held) {
        return held.stream()
                .map(GraphSession::closed)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    private static Optional<Exception> closed(final AutoCloseable each) {
        try {
            each.close();
            return Optional.empty();
        } catch (Exception unclosed) {
            return Optional.of(unclosed);
        }
    }
}
