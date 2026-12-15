package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ColumnFitsTest {

    @Test
    void givesTheFieldSentTheQuotedValueOneForANumberColumnAndItsValueCutForATextOne() {
        final String number = "{\"defaultUserMessage\":\"Unknown data integrity issue with resource: Value too long for"
                + " column \\\"provision_percentage DECIMAL(5, 2)\\\": \\\"32780.00 (7)\\\"; SQL statement:\"}";
        final String text = "Value too long for column \"SHORT_NAME CHARACTER VARYING(4)\": \"'agh37o' (6)\"";

        assertAll(
                () -> assertThat(ColumnFits.of(number, Map.of("provisioningPercentage", "32780", "minAge", "7")))
                        .containsExactly(Map.entry("provisioningPercentage", "1")),
                () -> assertThat(ColumnFits.of(text, Map.of("shortName", "agh37o")))
                        .containsExactly(Map.entry("shortName", "agh3")));
    }
}
