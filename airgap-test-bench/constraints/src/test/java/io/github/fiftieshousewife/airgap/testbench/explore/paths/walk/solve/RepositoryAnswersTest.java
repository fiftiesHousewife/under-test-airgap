package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.RowsFound;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RepositoryAnswersTest {

    private static final String BODY = "{\"name\":\"a\"}";
    private static final Approvals UNREACHABLE = new Approvals(
            ignoredEntity -> {
                throw new IllegalStateException("no database");
            },
            () -> {
                throw new IllegalStateException("no settings");
            });

    private static RowsFound pending(final int rows) {
        return call -> "findPending".equals(call.getName()) ? OptionalInt.of(rows) : OptionalInt.empty();
    }

    private static List<Passed> firstRoute(final RowsFound found) {
        final Choice first = GraphSolves.chosenWith(UNREACHABLE, BODY, found).get(0);
        return first.getRoute().getGates();
    }

    private static boolean looksUpThePending(final Passed p) {
        return String.valueOf(p.getInHandler()).contains("findPending");
    }

    @Test
    @DisplayName("A lookup no recorded query is matched to is left undecided, both its sides kept")
    void leavesALookupWithNoQueryUndecided() {
        assertThat(firstRoute(RowsFound.NONE_RECORDED)).anyMatch(p -> looksUpThePending(p) && !p.isDecided());
    }

    @Test
    @DisplayName("A route needing a row its query finds none of ends in its throw, so the body's route is taken")
    void takesTheRouteThatNeedsNoRow() {
        assertThat(firstRoute(pending(0))).noneMatch(RepositoryAnswersTest::looksUpThePending);
    }

    @Test
    @DisplayName("A route needing a row its query finds is taken, its gate decided")
    void takesTheRouteThroughARowFound() {
        assertThat(firstRoute(pending(1)))
                .anyMatch(p -> looksUpThePending(p) && p.isDecided());
    }
}
