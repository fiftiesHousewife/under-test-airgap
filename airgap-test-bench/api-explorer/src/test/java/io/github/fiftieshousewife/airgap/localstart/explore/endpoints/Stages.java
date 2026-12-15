package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.Builder;
import org.junit.jupiter.api.TestReporter;

// The stages of one run of the test for each POST endpoint: the stage each endpoint chosen succeeded from, and the
// next stage's starting rows, made from the rows of the endpoints that succeeded from the stage below. An endpoint
// not chosen, as with -Pairgap.endpoints=failed, counts at the stage its approved outcome succeeded from
@Builder
final class Stages {

    private final List<Operation> endpoints;
    private final List<Operation> chosen;
    private final ApprovedOutcomes outcomes;
    private final StageRows rows;
    private final TestReporter reporter;
    private final Map<String, EndpointOutcome> succeeded = new HashMap<>();

    List<Operation> left() {
        return chosen.stream().filter(endpoint -> !succeeded.containsKey(endpoint.key())).collect(Collectors.toList());
    }

    void ran(final Operation endpoint, final EndpointOutcome outcome) {
        if (outcome.hasSucceeded()) {
            succeeded.put(endpoint.key(), outcome);
        }
    }

    // The create that wrote each table's rows in the stage's starting rows: each endpoint that succeeded from a stage
    // below, the first by route where two wrote one table
    Map<String, String> writersBelow(final int stage) {
        final Map<String, String> writers = new TreeMap<>();
        endpoints.stream().map(this::outcomeOf).flatMap(Optional::stream)
                .filter(each -> each.getStage() < stage && !each.getTable().isEmpty())
                .sorted(Comparator.comparing(EndpointOutcome::getEndpoint))
                .forEach(each -> writers.putIfAbsent(each.getTable(), each.getEndpoint()));
        return writers;
    }

    // Whether the stage's starting rows were made: false if no endpoint succeeded from the stage below
    boolean madeRowsFor(final int stage) {
        final List<Operation> below = endpoints.stream().filter(endpoint -> outcomeOf(endpoint)
                .map(EndpointOutcome::getStage).orElse(-1) == stage - 1).collect(Collectors.toList());
        if (below.isEmpty()) {
            return false;
        }
        try {
            final List<String> failed = rows.next(stage - 1, below, writersBelow(stage - 1));
            reporter.publishEntry("stage " + stage, String.format(Locale.ROOT,
                    "starting rows from %d endpoints; not succeeded again: %s", below.size(), failed));
            return true;
        } catch (IOException | SQLException unmade) {
            throw new IllegalStateException(unmade);
        }
    }

    // How the endpoint succeeded in this run, or for one not chosen, as approved; empty if it didn't
    private Optional<EndpointOutcome> outcomeOf(final Operation endpoint) {
        if (chosen.stream().anyMatch(each -> each.key().equals(endpoint.key()))) {
            return Optional.ofNullable(succeeded.get(endpoint.key()));
        }
        try {
            return outcomes.approved(endpoint.key()).filter(EndpointOutcome::hasSucceeded);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
