package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class GuardTrialTest {

    private static final String MEMBER = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Member";

    private static Guard notActive(final Object... candidates) {
        return Guard.builder().entity(MEMBER).method("isNotActive").descriptor("()Z").passes(false)
                .candidates(Arrays.asList(candidates)).build();
    }

    @Test
    void findsTheValueOfTheFieldThatPassesTheCheck() {
        assertThat(new GuardTrial(GuardTrialTest.class.getClassLoader()).passing(notActive(1, 0, "status", 100, 300,
                600), "status")).contains(300);
    }

    @Test
    void findsNothingWhenNoCandidatePasses() {
        assertThat(new GuardTrial(GuardTrialTest.class.getClassLoader()).passing(notActive(100, 600), "status"))
                .isEmpty();
    }
}
