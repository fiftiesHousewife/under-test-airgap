package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AllowedValuesTest {

    @Test
    void leavesANumberAsSentWhereItsBoundIsADate() {
        assertThat(AllowedValues.fittedTo("integer", limits("minimum", "2026-06-30", "maximum", "2"), "1"))
                .isEqualTo("1");
    }

    @Test
    void bringsANumberWithinItsBoundsToTheLowestAndAboveAnExclusiveMinimum() {
        final Map<String, String> type = limits("minimum", "1", "maximum", "2");
        final Map<String, String> amount = limits("minimum", "0", "exclusiveMinimum", "true");

        assertAll(
                () -> assertThat(AllowedValues.fittedTo("integer", type, "8358227")).isEqualTo("1"),
                () -> assertThat(AllowedValues.fittedTo("integer", type, "-3")).isEqualTo("1"),
                () -> assertThat(AllowedValues.fittedTo("integer", type, "1")).isEqualTo("1"),
                () -> assertThat(AllowedValues.fittedTo("number", amount, "0")).isEqualTo("1"),
                () -> assertThat(AllowedValues.fittedTo("number", amount, "60")).isEqualTo("60"));
    }

    @Test
    void cutsTextToItsMaximumLengthAndRepeatsItToItsMinimum() {
        assertAll(
                () -> assertThat(AllowedValues.fittedTo("string", limits("maxLength", "4"), "ag3typ"))
                        .isEqualTo("ag3t"),
                () -> assertThat(AllowedValues.fittedTo("string", limits("minLength", "8"), "ag3typ"))
                        .isEqualTo("ag3typag"),
                () -> assertThat(AllowedValues.fittedTo("string", limits("minLength", "3", "maxLength", "2147483647"),
                        "ag3typ")).isEqualTo("ag3typ"),
                () -> assertThat(AllowedValues.fittedTo("string", Map.of(), "ag3typ")).isEqualTo("ag3typ"));
    }

    private static Map<String, String> limits(final String... keysAndValues) {
        final Map<String, String> limits = new LinkedHashMap<>();
        for (int each = 0; each < keysAndValues.length; each += 2) {
            limits.put(keysAndValues[each], keysAndValues[each + 1]);
        }
        return limits;
    }
}
