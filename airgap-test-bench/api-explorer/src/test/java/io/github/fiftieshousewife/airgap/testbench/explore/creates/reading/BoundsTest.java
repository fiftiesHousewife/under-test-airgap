package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BoundsTest {

    private static Map<String, String> limits(final String type, final int size, final int scale) {
        return ColumnBounds.of(Column.builder().name("rate").type(type).size(size).scale(scale).build()).getLimits();
    }

    @Test
    @DisplayName("A number column holds its type's range: a whole number's, or a decimal's from its digits")
    void boundsANumberColumnByItsType() {
        assertAll(
                () -> assertThat(limits("SMALLINT", 5, 0)).containsEntry("maximum", "32767")
                        .containsEntry("minimum", "-32768"),
                () -> assertThat(limits("DECIMAL", 19, 6)).containsEntry("maximum", "9999999999999.999999"),
                () -> assertThat(limits("numeric", 5, 2)).containsEntry("minimum", "-999.99"),
                () -> assertThat(limits("DOUBLE PRECISION", 53, 0)).isEmpty());
    }

    @Test
    @DisplayName("A message's range gives the field a minimum and a maximum, not a closed set of the two ends")
    void readsARangeAsBoundsNotAClosedSet() {
        final TryOutcome read = TryOutcome.builder().status(400).text("{\"errors\": [{\"parameterName\": \"frequency\","
                + " \"defaultUserMessage\": \"The parameter `frequency` must be between 1 and 5.\", \"args\":"
                + " [{\"value\": 8982419}, {\"value\": 1}, {\"value\": 5}]}]}").build();
        assertThat(MessageRules.of(read, Map.of("frequency", "8982419"), "POST /reports").stream()
                .map(rule -> rule.getKeyword() + " " + rule.getValues())
                .collect(Collectors.toList())).containsExactlyInAnyOrder("minimum [1]", "maximum [5]");
    }
}
