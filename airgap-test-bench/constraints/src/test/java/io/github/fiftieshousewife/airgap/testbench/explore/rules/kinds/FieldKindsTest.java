package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FieldKindsTest {

    @Test
    @DisplayName("A number type takes only a number, text any value, and another type can't be judged")
    void judgesAValueByItsType() {
        assertAll(
                () -> assertThat(Kinds.TYPE.kind().judged(held("integer"), Map.of("term", "12"))).contains(true),
                () -> assertThat(Kinds.TYPE.kind().judged(held("number"), Map.of("term", "x"))).contains(false),
                () -> assertThat(Kinds.TYPE.kind().judged(held("string"), Map.of("term", "x"))).contains(true),
                () -> assertThat(Kinds.TYPE.kind().judged(held("boolean"), Map.of("term", "x"))).isEmpty());
    }

    @Test
    @DisplayName("Of a number type and text, the firmer is the stricter, and x is a value only text takes")
    void ordersANumberTypeOverTextWithX() {
        final TestHeld number = new TestHeld("term", List.of("integer"), 0);
        final TestHeld text = new TestHeld("term", List.of("string"), 2);
        assertThat(Kinds.TYPE.kind().ordered(text, number)).contains(new Order<>(number, text, "x"));
    }

    @Test
    @DisplayName("Required is met by a body sending the field, or by any body where the rule holds false")
    void judgesRequiredByTheFieldSent() {
        assertAll(
                () -> assertThat(Kinds.REQUIRED.kind().judged(held(), Map.of())).contains(false),
                () -> assertThat(Kinds.REQUIRED.kind().judged(held("false"), Map.of())).contains(true),
                () -> assertThat(Kinds.REQUIRED.kind().isComparedAcrossSources()).isFalse());
    }

    @Test
    @DisplayName("A value chosen must match a pattern and be none of the values refused; values to try judge nothing")
    void judgesAValueChosenByPatternAndRefusedValues() {
        assertAll(
                () -> assertThat(Kinds.PATTERN.kind().valueMeets(held("^[a-z]+$"), Map.of("term", "ab"))).isTrue(),
                () -> assertThat(Kinds.PATTERN.kind().valueMeets(held("^[a-z]+$"), Map.of("term", "A1"))).isFalse(),
                () -> assertThat(Kinds.PATTERN.kind().valueMeets(held("(["), Map.of("term", "A1"))).isTrue(),
                () -> assertThat(Kinds.NOT.kind().valueMeets(held("A1"), Map.of("term", "A1"))).isFalse(),
                () -> assertThat(Kinds.EXAMPLES.kind().valueMeets(held("A1"), Map.of("term", "B2"))).isTrue());
    }

    @Test
    @DisplayName("Bounds, types, formats and patterns limit a value; closed sets and values to try offer values")
    void holdsWhichKindsAreLimits() {
        assertThat(List.of(Kinds.values())).filteredOn(each -> each.kind().isLimit())
                .containsExactlyInAnyOrder(Kinds.TYPE, Kinds.FORMAT, Kinds.MINIMUM, Kinds.MAXIMUM,
                        Kinds.EXCLUSIVE_MINIMUM, Kinds.EXCLUSIVE_MAXIMUM, Kinds.MIN_LENGTH, Kinds.MAX_LENGTH,
                        Kinds.MIN_ITEMS, Kinds.MAX_ITEMS, Kinds.PATTERN);
    }

    private static TestHeld held(final String... values) {
        return new TestHeld("term", List.of(values), 0);
    }
}
