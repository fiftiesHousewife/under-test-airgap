package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SlotsTest {

    @Test
    @DisplayName("A term's slots are the same wherever it was first looked at, deep inside another term or not")
    void findsATermsSlotsWhereverItWasFirstLookedAt() {
        final Term chain = sums(150);
        Slots.slots(chain, new HashSet<>(), 100);
        assertThat(Slots.slots(chain, new HashSet<>(), 0)).containsExactly(1);
    }

    private static Term sums(final int links) {
        return links == 0 ? new Param(1) : new Operation("+", sums(links - 1), new Const((long) links));
    }
}
