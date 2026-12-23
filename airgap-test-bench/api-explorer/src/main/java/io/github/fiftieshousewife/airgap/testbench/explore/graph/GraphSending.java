package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.WantedValues;
import io.github.fiftieshousewife.airgap.testbench.explore.replay.ReplaySending;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.io.IOException;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import lombok.Builder;

// Sends a create's body to the application the test bench keeps running, as the explorer sends a try: to the
// operation's address, if it is the application's own, with the login's headers and the id the agent keeps the
// request's records by. Before each, it lists no place whose values the agent is to keep, as the graph reads only
// which way each comparison went; after each, it reads the request's records, which the agent completes as the
// request ends, before the exception it met
@Builder
final class GraphSending implements GraphLoop.Sender {

    private final Operation operation;
    private final ExploreSettings settings;
    private final Map<String, String> login;
    private final Map<String, String> path;
    private final ServerFaults faults;
    private final RequestEvidence evidence;

    @Override
    public GraphSent send(final Map<String, Object> body) throws IOException {
        final String id = faults.nextId();
        WantedValues.write(evidence.comparisons(), id, Collections.emptyList());
        final Sent sent = operation.sent(path);
        if (!settings.allows(sent.getUrl())) {
            throw new IOException(String.format(Locale.ROOT, "%s isn't the application's own address", sent.getUrl()));
        }
        final ReplaySending.Response response = ReplaySending.send(sent.toBuilder().body(JsonWriting.of(body)).build(),
                login, id);
        final int compared = evidence.read(id);
        final boolean success = response.getStatus() / 100 == 2;
        return new GraphSent(id, response.getStatus(), response.getBody(),
                success ? null : faults.lastThrown().orElse(null), compared);
    }
}
