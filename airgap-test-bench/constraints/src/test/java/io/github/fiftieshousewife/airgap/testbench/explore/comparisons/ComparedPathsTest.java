package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComparedPathsTest {

    private static final Map<String, String> BODY = sentBody();

    @Test
    @DisplayName("A comparison read by a getter of a property the body lacks is no field's, whatever it holds")
    void tiesAnotherPropertysComparisonToNoField() {
        assertThat(ComparedPaths.byValue(compared("getIncludeOutstandingAmount", "8803199", "0"), BODY)).isEmpty();
    }

    @Test
    @DisplayName("True or false, compared everywhere, ties a comparison to no field by its value")
    void tiesABooleanToNoField() {
        assertThat(ComparedPaths.byValue(compared("get", "true"), BODY)).isEmpty();
    }

    @Test
    @DisplayName("A whole number below 100, as a loop compares its counter with, ties a comparison to no field")
    void tiesASmallNumberToNoField() {
        assertThat(ComparedPaths.byValue(new Comparison("ints", null, Arrays.asList("1", "4"), Collections.emptyList()),
                Map.of("id", "1", "name", "a3k9"))).isEmpty();
    }

    @Test
    @DisplayName("A comparison with a constant, or read by the getter of a field sent, is the field sent its value")
    void tiesAValueSentToItsField() {
        assertAll(
                () -> assertThat(ComparedPaths.byValue(compared("ZERO", "8803199", "0"), BODY)).contains("entityId"),
                () -> assertThat(ComparedPaths.byValue(compared("getEntityId", "8803199", "0"), BODY))
                        .contains("entityId"));
    }

    private static Comparison compared(final String read, final String... values) {
        return new Comparison("compareTo", read, Arrays.asList(values), Collections.emptyList());
    }

    private static Map<String, String> sentBody() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("entityId", "8803199");
        body.put("manualEntriesAllowed", "true");
        return body;
    }

    @Test
    @DisplayName("A regular expression a field was matched with is its pattern, and no value to try")
    void givesTheExpressionAFieldWasMatchedWithAsItsPattern() {
        assertThat(ComparedPaths.byKeyword(List.of(new Comparison("matches", null,
                Arrays.asList("extra_details", "^[a-zA-Z][a-zA-Z0-9_]{0,48}$"), Collections.emptyList())),
                Map.of("datatableName", "extra_details")))
                .containsExactly(Map.entry("datatableName",
                        Map.of("pattern", List.of("^[a-zA-Z][a-zA-Z0-9_]{0,48}$"))));
    }
}
