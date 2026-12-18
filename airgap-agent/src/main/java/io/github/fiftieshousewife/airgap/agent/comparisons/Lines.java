package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import java.io.File;
import java.io.IOException;
import java.util.List;

// A comparison's JSON line, and the lines appended to the file as the agent's own work
final class Lines {

    private static final OwnWork OWN_WORK = Gate.ownWork();

    private Lines() {
    }

    static Json of(final int number, final List<String> values, final List<String> among) {
        final Place place = Places.get(number);
        return new Json()
                .field("id", ServedRequests.currentRequest())
                .field("at", place.getAt())
                .number("comparison", place.getComparison())
                .field("kind", place.getKind())
                .field("read", place.getRead())
                .array("values", values)
                .array("among", among)
                .field("relation", place.getRelation());
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    static void append(final File into, final List<String> lines) {
        OWN_WORK.starts();
        try {
            for (final String line : lines) {
                TestBenchFiles.append(into, line);
            }
        } catch (IOException | RuntimeException unwritable) {
            // A comparison the agent can't keep is left out: the explorer still has the response and its exception.
        } finally {
            OWN_WORK.ends();
        }
    }
}
