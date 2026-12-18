package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BoundTest {

    @Test
    @DisplayName("A value equal to a bound is within it, unless the bound is exclusive")
    void takesAValueEqualToAnInclusiveBoundOnly() {
        assertAll(
                () -> assertThat(RuleKind.MINIMUM.kind().verdict(held("1"), term("1")))
                        .isEqualTo(Verdict.MEETS),
                () -> assertThat(RuleKind.EXCLUSIVE_MINIMUM.kind().verdict(held("1"), term("1")))
                        .isEqualTo(Verdict.BREAKS),
                () -> assertThat(RuleKind.MAX_LENGTH.kind().verdict(held("3"), term("abcd")))
                        .isEqualTo(Verdict.BREAKS),
                () -> assertThat(RuleKind.MIN_ITEMS.kind().verdict(held("1"), term("a")))
                        .isEqualTo(Verdict.UNKNOWN));
    }

    @Test
    @DisplayName("Of lower bounds the highest stands for them all, of upper bounds the lowest")
    void combinesBoundsToTheTightest() {
        assertAll(
                () -> assertThat(RuleKind.MINIMUM.kind().combination(List.of(held("1"),
                        held("5"))).map(Combination::getKept))
                        .contains(held("5")),
                () -> assertThat(RuleKind.MAXIMUM.kind().combination(List.of(held("1"),
                        held("5"))).map(Combination::getKept))
                        .contains(held("1")),
                () -> assertThat(RuleKind.MAXIMUM.kind().combination(List.of(held("1"), held("x")))).isEmpty());
    }

    @Test
    @DisplayName("Of two lengths the tighter is the stricter, and text of the looser's length only it takes")
    void ordersLengthsWithTextOfTheLooserLength() {
        assertThat(RuleKind.MAX_LENGTH.kind().order(held("2"), held("4")))
                .contains(new Order<>(held("2"), held("4"), "xxxx"));
    }

    private static TestHeld held(final String bound) {
        return new TestHeld("term", List.of(bound));
    }

    private static RequestValues term(final String value) {
        return RequestValues.of(Map.of("term", value));
    }
}
