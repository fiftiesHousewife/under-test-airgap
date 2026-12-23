package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.BodyTexts;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphSession;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.KeptApplication;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.ReplaySending;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.Closeable;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.Builder;

// The creates' runs through their handlers' graphs, in one session opened at the first (see GraphRun#open), so the
// application's classes are read once for the creates and every fresh row after them, and closed with the explorer
@Builder
final class GraphSessions implements Closeable {

    private final KeptApplication.Running app;
    private final ExploreSettings settings;
    private final ServerFaults faults;
    private final CreatesRun.Sender sender;
    private GraphSession session;
    private IOException unopened;

    // How each create ended; once the session can't be opened, the same failure for every run after
    Map<String, Next> run(final List<String> creates) throws IOException {
        if (unopened != null) {
            throw unopened;
        }
        if (session == null) {
            session = opened();
        }
        return session.run(creates);
    }

    private GraphSession opened() throws IOException {
        try {
            return GraphRun.builder()
                    .app(KeptApplication.of(app))
                    .settings(settings)
                    .faults(faults)
                    .wire((create, body, request) -> answered(sender.send(create, BodyTexts.texts(body), request)))
                    .build()
                    .open();
        } catch (IOException failed) {
            unopened = failed;
            throw failed;
        }
    }

    @Override
    public void close() throws IOException {
        if (session != null) {
            session.close();
        }
    }

    private static ReplaySending.Response answered(final TrySent sent) {
        return new ReplaySending.Response(sent.getStatus(), sent.getText(), sent.getRequestId());
    }
}
