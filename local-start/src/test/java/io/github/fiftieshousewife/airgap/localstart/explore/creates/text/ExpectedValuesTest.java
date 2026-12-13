package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExpectedValuesTest {

    private static final String START = "{\"errors\": [{\"developerMessage\": \"Failed data validation due to:"
            + " chart.slabs.range.start.incorrect.\", \"args\": [{}, {\"value\": [0, 1000]}]}]}";

    // 0 is held by several fields, so it can't say which one; 1000 by one only
    @Test
    void sendsTheOneFieldHoldingOneOfAnErrorsTwoValuesTheOther() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("charts[0].chartSlabs[0].fromPeriod", "0");
        sent.put("charts[0].chartSlabs[0].amountRangeFrom", "1000");
        sent.put("digitsAfterDecimal", "0");
        final String named = START.replace("\"developerMessage\"", "\"parameterName\": \"fromPeriod\","
                + " \"developerMessage\"");

        assertAll(
                () -> assertThat(ExpectedValues.of(START, sent))
                        .containsExactly(Map.entry("charts[0].chartSlabs[0].amountRangeFrom", "0")),
                () -> assertThat(ExpectedValues.of(named, sent)).isEmpty(),
                () -> assertThat(ExpectedValues.of("not json", sent)).isEmpty());
    }
}
