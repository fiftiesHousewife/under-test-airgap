package io.github.fiftieshousewife.airgap.agentapi.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

// What JsonText reads is written back as JSON: objects in their order, a whole number without a decimal point, text
// with its quotes and backslashes escaped, and each control character by its number.
class JsonWritingTest {

    @Test
    void writesWhatJsonTextReads() {
        final Map<String, Object> value = new LinkedHashMap<>();
        value.put("name", "a \"b\" \\ c\n\u0001");
        value.put("list", Arrays.asList(1.0, 2.5, true, null));
        final String written = JsonWriting.of(value);
        assertAll(
                () -> assertThat(written).isEqualTo("{\"name\":\"a \\\"b\\\" \\\\ c\\u000a\\u0001\","
                        + "\"list\":[1,2.5,true,null]}"),
                () -> assertThat(JsonText.parse(written)).isEqualTo(value),
                () -> assertThat(JsonWriting.quoted("tab\there")).isEqualTo("\"tab\\u0009here\""));
    }

    @Test
    void writesANumberJsonCantHoldAsNullAndAnyOtherObjectAsQuotedText() {
        final String written = JsonWriting.of(Arrays.asList(Double.NaN, Float.POSITIVE_INFINITY, 7L,
                new BigDecimal("2.50"), TimeUnit.DAYS, LocalDate.of(2024, 2, 29)));
        assertThat(written).isEqualTo("[null,null,7,2.50,\"DAYS\",\"2024-02-29\"]");
    }
}
