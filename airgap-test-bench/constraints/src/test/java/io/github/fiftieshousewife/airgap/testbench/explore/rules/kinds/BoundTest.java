package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BoundTest {

    @Test
    @DisplayName("A value equal to a bound is within it, unless the bound is exclusive")
    void takesAValueEqualToAnInclusiveBoundOnly() {
        assertAll(
                () -> assertThat(RuleKind.MINIMUM.kind().judged(held("1"), Map.of("term", "1"))).contains(true),
                () -> assertThat(RuleKind.EXCLUSIVE_MINIMUM.kind().judged(held("1"), Map.of("term", "1")))
                        .contains(false),
                () -> assertThat(RuleKind.MAX_LENGTH.kind().judged(held("3"), Map.of("term", "abcd"))).contains(false),
                () -> assertThat(RuleKind.MIN_ITEMS.kind().judged(held("1"), Map.of("term", "a"))).isEmpty());
    }

    @Test
    @DisplayName("Of lower bounds the highest stands for them all, of upper bounds the lowest")
    void combinesBoundsToTheTightest() {
        assertAll(
                () -> assertThat(RuleKind.MINIMUM.kind().combined(List.of(held("1"),
                        held("5"))).map(Combination::getKept))
                        .contains(held("5")),
                () -> assertThat(RuleKind.MAXIMUM.kind().combined(List.of(held("1"),
                        held("5"))).map(Combination::getKept))
                        .contains(held("1")),
                () -> assertThat(RuleKind.MAXIMUM.kind().combined(List.of(held("1"), held("x")))).isEmpty());
    }

    @Test
    @DisplayName("Of two lengths the tighter is the stricter, and text of the looser's length only it takes")
    void ordersLengthsWithTextOfTheLooserLength() {
        assertThat(RuleKind.MAX_LENGTH.kind().ordered(held("2"), held("4")))
                .contains(new Order<>(held("2"), held("4"), "xxxx"));
    }

    private static TestHeld held(final String bound) {
        return new TestHeld("term", List.of(bound));
    }
}
