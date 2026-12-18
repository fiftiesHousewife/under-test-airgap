package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClosedSetTest {

    private static final Kind CLOSED = RuleKind.ENUM.kind();

    @Test
    @DisplayName("A value is judged by whether the set holds it")
    void judgesAValueByTheSet() {
        assertAll(
                () -> assertThat(CLOSED.verdict(set("DAILY", "WEEKLY"), term("DAILY")))
                        .isEqualTo(Verdict.MEETS),
                () -> assertThat(CLOSED.verdict(set("DAILY", "WEEKLY"), term("YEARLY")))
                        .isEqualTo(Verdict.BREAKS),
                () -> assertThat(CLOSED.verdict(set("DAILY"), RequestValues.none())).isEqualTo(Verdict.UNKNOWN));
    }

    @Test
    @DisplayName("Sets of equal rank are intersected in the first's order; sets sharing nothing combine to none")
    void intersectsSetsOfEqualRank() {
        assertAll(
                () -> assertThat(CLOSED.combination(List.of(set("A", "B", "C"), set("C", "B")))
                        .map(Combination::getValues)).contains(List.of("B", "C")),
                () -> assertThat(CLOSED.combination(List.of(set("A"), set("B")))).isEmpty());
    }

    @Test
    @DisplayName("A set inside the other is the stricter, and the looser's first value outside it the looser's alone")
    void ordersASetInsideTheOtherAsTheStricter() {
        assertThat(CLOSED.order(set("A", "B", "C"), set("B")))
                .contains(new Order<>(set("B"), set("A", "B", "C"), "A"));
    }

    private static TestHeld set(final String... values) {
        return new TestHeld("term", List.of(values));
    }

    private static RequestValues term(final String value) {
        return RequestValues.of(Map.of("term", value));
    }
}
