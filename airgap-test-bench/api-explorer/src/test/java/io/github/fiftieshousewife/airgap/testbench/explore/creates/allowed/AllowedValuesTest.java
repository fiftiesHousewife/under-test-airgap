package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AllowedValuesTest {

    @Test
    void keepsAConstantAndSendsTheNextNotYetSentInPlaceOfAnyOtherValue() {
        final AllowedValues roles = new AllowedValues("string", Arrays.asList("PAYER", "PAYEE"),
                Collections.emptyMap());
        roles.sent("PAYER");

        assertAll(
                () -> assertThat(roles.fitted("PAYER")).contains("PAYER"),
                () -> assertThat(roles.fitted("ags157")).contains("PAYEE"),
                () -> assertThat(roles.fitted("ag2kd0")).isEmpty());
    }

    @Test
    void leavesANumberAsSentWhereItsBoundIsADate() {
        final AllowedValues later = new AllowedValues("integer", Collections.emptyList(), limits("minimum",
                "2026-06-30", "maximum", "2"));

        assertThat(later.fitted("1")).contains("1");
    }

    @Test
    void bringsANumberWithinItsBoundsToTheLowestAndAboveAnExclusiveMinimum() {
        final AllowedValues type = new AllowedValues("integer", Collections.emptyList(), limits("minimum", "1",
                "maximum", "2"));
        final AllowedValues amount = new AllowedValues("number", Collections.emptyList(), limits("minimum", "0",
                "exclusiveMinimum", "true"));

        assertAll(
                () -> assertThat(type.fitted("8358227")).contains("1"),
                () -> assertThat(type.fitted("-3")).contains("1"),
                () -> assertThat(type.fitted("1")).contains("1"),
                () -> assertThat(amount.fitted("0")).contains("1"),
                () -> assertThat(amount.fitted("60")).contains("60"));
    }

    @Test
    void cutsTextToItsMaximumLengthAndRepeatsItToItsMinimum() {
        assertAll(
                () -> assertThat(new AllowedValues("string", Collections.emptyList(), limits("maxLength", "4"))
                        .fitted("ag3typ")).contains("ag3t"),
                () -> assertThat(new AllowedValues("string", Collections.emptyList(), limits("minLength", "8"))
                        .fitted("ag3typ")).contains("ag3typag"),
                () -> assertThat(new AllowedValues("string", Collections.emptyList(), limits("minLength", "3",
                        "maxLength", "2147483647")).fitted("ag3typ")).contains("ag3typ"),
                () -> assertThat(new AllowedValues("string", Collections.emptyList(), Map.of()).fitted("ag3typ"))
                        .isEqualTo(Optional.of("ag3typ")));
    }

    @Test
    void checksTextAgainstItsPattern() {
        final AllowedValues code = new AllowedValues("string", Collections.emptyList(), limits("pattern",
                "^[A-Z]{3}$"));

        assertAll(
                () -> assertThat(code.matches("USD")).isTrue(),
                () -> assertThat(code.matches("ag3typ")).isFalse());
    }

    private static Map<String, String> limits(final String... keysAndValues) {
        final Map<String, String> limits = new LinkedHashMap<>();
        for (int each = 0; each < keysAndValues.length; each += 2) {
            limits.put(keysAndValues[each], keysAndValues[each + 1]);
        }
        return limits;
    }
}
