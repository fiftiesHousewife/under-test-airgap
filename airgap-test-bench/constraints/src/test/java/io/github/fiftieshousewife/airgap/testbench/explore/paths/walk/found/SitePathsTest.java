package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

final class SitePathsTest {

    private static final Site SITE = Site.builder().place("a/B.m()V@4").kind("throw").build();

    private final List<PathTo> kept = new ArrayList<>();
    private final SitePaths paths = new SitePaths(kept::add, p -> kept.removeIf(o -> o == p));

    @Test
    void twoPathsDifferingInOneConditionHoldingOrNotAreOnePathWithoutIt() {
        add(holds(1), holds(2));
        add(holds(1), fails(2));
        assertThat(shown()).containsExactly("[p1 == 1]");
    }

    @Test
    void mergingAgainWhereTheMergedPathHasATwin() {
        add(holds(1), holds(2), holds(3));
        add(holds(1), holds(2), fails(3));
        add(holds(1), fails(2));
        assertThat(shown()).containsExactly("[p1 == 1]");
    }

    @Test
    void aPathAnotherCoversIsNotKept() {
        add(holds(1));
        add(holds(1), holds(2));
        assertThat(shown()).containsExactly("[p1 == 1]");
    }

    @Test
    void aPathCoveringOthersReplacesThem() {
        add(holds(1), holds(2));
        add(holds(1), holds(3));
        add(holds(1));
        assertThat(shown()).containsExactly("[p1 == 1]");
    }

    @Test
    void pathsDifferingInTwoConditionsStayApart() {
        add(holds(1), holds(2));
        add(fails(1), fails(2));
        assertThat(shown()).containsExactly("[p1 == 1, p2 == 2]", "[p1 != 1, p2 != 2]");
    }

    private void add(final Condition... conditions) {
        paths.add(new PathTo(Arrays.asList(conditions), SITE));
    }

    private List<String> shown() {
        return kept.stream()
                .map(p -> p.getConditions().toString())
                .collect(Collectors.toList());
    }

    private static Condition holds(final int slot) {
        return new Condition("==", new Param(slot), new Const(slot));
    }

    private static Condition fails(final int slot) {
        return new Condition("!=", new Param(slot), new Const(slot));
    }
}
