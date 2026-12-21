package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.ManyWays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class ReachingTest {

    @Test
    @DisplayName("A site reached by more ways than are listed is kept, though every way listed is ruled out")
    void keepsASiteWhoseWayTakenIsNotListed() {
        assertThat(WalkFixtures.limited(Limits.builder().ways(2).build())
                .paths(Type.getInternalName(ManyWays.class), "create", "(Ljava/lang/String;)V"))
                .extracting(WalkFixtures::described)
                .filteredOn(p -> p.contains("body.empty"))
                .singleElement()
                .satisfies(p -> assertThat(p).contains("ways not listed", "isEmpty() != 0"));
    }
}
