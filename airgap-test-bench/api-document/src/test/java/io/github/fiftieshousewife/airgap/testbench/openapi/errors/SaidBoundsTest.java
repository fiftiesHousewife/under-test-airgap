package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SaidBoundsTest {

    @Test
    @DisplayName("A negated bound is the bound on its own side, not the other")
    void readsANegatedBoundOnItsOwnSide() {
        assertAll(
                () -> assertThat(SaidBounds.of("The parameter `x` must not be greater than 100"))
                        .isEqualTo(Map.of("maximum", "100")),
                () -> assertThat(SaidBounds.of("The parameter `x` cannot be less than 0"))
                        .isEqualTo(Map.of("minimum", "0")),
                () -> assertThat(SaidBounds.of("must not be more than maximum value 9999999999999.999999"))
                        .isEqualTo(Map.of("maximum", "9999999999999.999999")));
    }

    @Test
    @DisplayName("A message with two bounds gives both")
    void readsBothBoundsOfAMessage() {
        assertAll(
                () -> assertThat(SaidBounds.of("must be greater than 0 and less than or equal to 100"))
                        .isEqualTo(Map.of("exclusiveMinimum", "0", "maximum", "100")),
                () -> assertThat(SaidBounds.of("must be greater than or equal to 1 and less than or equal to 12"))
                        .isEqualTo(Map.of("minimum", "1", "maximum", "12")));
    }

    @Test
    @DisplayName("A date, an exponent or a number in a name gives no bound")
    void readsNoBoundFromADateOrAnExponent() {
        assertAll(
                () -> assertThat(SaidBounds.of("must be greater than 2026-12-17")).isEmpty(),
                () -> assertThat(SaidBounds.of("must be less than 1.5e3")).isEmpty(),
                () -> assertThat(SaidBounds.of("must be between 2020-01-01 and 2026-12-31")).isEmpty(),
                () -> assertThat(SaidBounds.of("must be less than or equal to the provided date: 2026-12-17"))
                        .isEmpty());
    }

    @Test
    @DisplayName("Less than the maximum value is an exclusive maximum")
    void readsLessThanTheMaximumValueAsExclusive() {
        assertThat(SaidBounds.of("must be less than the maximum value 9999"))
                .isEqualTo(Map.of("exclusiveMaximum", "9999"));
    }

    @Test
    @DisplayName("A count of characters or items is a length, an exclusive count one further in")
    void readsACountAsALength() {
        assertAll(
                () -> assertThat(SaidBounds.of("size must be between 1 and 50"))
                        .isEqualTo(Map.of("minLength", "1", "maxLength", "50")),
                () -> assertThat(SaidBounds.of("Password must contain more than 8 characters"))
                        .isEqualTo(Map.of("minLength", "9")),
                () -> assertThat(SaidBounds.of("must hold at most 3 items")).isEqualTo(Map.of("maxItems", "3")));
    }
}
