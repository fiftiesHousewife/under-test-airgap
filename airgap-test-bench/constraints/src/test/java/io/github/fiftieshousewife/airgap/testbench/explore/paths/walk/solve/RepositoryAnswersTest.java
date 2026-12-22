package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.FoundRows;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RepositoryAnswersTest {

    private static final String BODY = "{\"name\":\"a\"}";
    private static final String AT_THE_LOOKUP = Approvals.class.getName() + ".create(Approvals.java:26)";
    private static final Approvals UNREACHABLE = new Approvals(
            ignoredEntity -> {
                throw new IllegalStateException("no database");
            },
            () -> {
                throw new IllegalStateException("no settings");
            });

    private static List<Passed> firstRoute(final List<FoundRows> found) {
        final Choice first = GraphSolves.chosen(UNREACHABLE, BODY, found).get(0);
        return first.getRoute().getGates();
    }

    private static boolean looksUpThePending(final Passed p) {
        return String.valueOf(p.getInHandler()).contains("findPending");
    }

    @Test
    @DisplayName("A lookup no recorded query is matched to is left undecided, both its sides kept")
    void leavesALookupWithNoQueryUndecided() {
        assertThat(firstRoute(Collections.emptyList())).anyMatch(p -> looksUpThePending(p) && !p.isDecided());
    }

    @Test
    @DisplayName("A route needing a row its query found none of ends in its throw, so the body's route is taken")
    void takesTheRouteThatNeedsNoRow() {
        final FoundRows none = new FoundRows(AT_THE_LOOKUP, 0, true);
        assertThat(firstRoute(Collections.singletonList(none))).noneMatch(RepositoryAnswersTest::looksUpThePending);
    }

    @Test
    @DisplayName("A route needing a row a query recorded at the call found is taken, its gate decided")
    void takesTheRouteThroughARowFound() {
        final FoundRows pending = new FoundRows(AT_THE_LOOKUP, 1, true);
        assertThat(firstRoute(Collections.singletonList(pending)))
                .anyMatch(p -> looksUpThePending(p) && p.isDecided());
    }
}
