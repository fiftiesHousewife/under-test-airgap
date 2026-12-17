package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A 400 offers a field the values an entry naming it holds, but its name and the value sent; those listed as one of [
// ... ]; the least whole number above a bound; and a range's bounds, whole numbers as whole numbers. An entry that
// doesn't say which values the field takes offers none, nor does one naming a field the request didn't hold, nor a
// response that isn't JSON
class OfferedValuesTest {

    private static final String UNSUPPORTED = "{\"errors\": [{\"parameterName\": \"command\", \"developerMessage\":"
            + " \"The query parameter command has an unsupported value of: made-up\", \"args\": [{\"value\":"
            + " \"command\"}, {\"value\": \"made-up\"}, {\"value\": [\"activate\", \"close\"]}]}]}";
    private static final String LISTED = "{\"errors\": [{\"field\": \"accountType\", \"message\":"
            + " \"The parameter accountType must be one of [ 1, 2 ] .\"}]}";
    private static final String BOUND = "{\"errors\": [{\"field\": \"amount\", \"message\":"
            + " \"The parameter amount must be greater than 0.\"}]}";
    private static final String RANGE = "{\"errors\": [{\"developerMessage\": \"The parameter `type` must be between 1"
            + " and 5.\", \"parameterName\": \"type\", \"args\": [{\"value\": 6118027}, {\"value\": 1},"
            + " {\"value\": 5}]}]}";
    private static final String NOT_ABOVE = "{\"errors\": [{\"field\": \"threshold\", \"message\":"
            + " \"The parameter threshold must be not greater than 100.\"}]}";
    private static final String MANDATORY = "{\"errors\": [{\"field\": \"name\", \"message\": \"The parameter name"
            + " is mandatory.\", \"args\": [{\"value\": \"name\"}, {\"value\": \"other\"}]}]}";

    private static Map<String, String> sent(final String name, final String value) {
        return Collections.singletonMap(name, value);
    }

    @Test
    void offersTheValuesAnEntryHoldsListsOrABoundAllows() {
        assertAll(
                () -> assertThat(OfferedValues.of(UNSUPPORTED, sent("command", "made-up")))
                        .containsEntry("command", new LinkedHashSet<>(Arrays.asList("activate", "close"))),
                () -> assertThat(OfferedValues.of(LISTED, sent("accountType", "x")))
                        .containsEntry("accountType", new LinkedHashSet<>(Arrays.asList("1", "2"))),
                () -> assertThat(OfferedValues.of(BOUND, sent("amount", "0")))
                        .containsEntry("amount", Collections.singleton("1")),
                () -> assertThat(OfferedValues.of(NOT_ABOVE, sent("threshold", "5226643")))
                        .containsEntry("threshold", Collections.singleton("100")),
                () -> assertThat(OfferedValues.of(RANGE, sent("type", "6118027")))
                        .containsEntry("type", new LinkedHashSet<>(Arrays.asList("1", "5"))));
    }

    @Test
    void offersNothingWhereTheEntryDoesntSayWhichValuesTheFieldTakesOrNamesAFieldNotSent() {
        assertAll(
                () -> assertThat(OfferedValues.of(MANDATORY, sent("name", ""))).isEmpty(),
                () -> assertThat(OfferedValues.of(LISTED, sent("other", "x"))).isEmpty(),
                () -> assertThat(OfferedValues.of("Bad Request", sent("amount", "0"))).isEmpty());
    }

    // A pattern quoted in backticks, as an API's message does, or in quotes, as Spring's conversion failure does
    @Test
    void readsTheDatePatternAnErrorQuotesForEachFieldItNames() {
        final String response = "{\"errors\": [{\"parameterName\": \"fromDate\", \"defaultUserMessage\": \"The"
                + " parameter `fromDate` is invalid based on the dateFormat: `dd MMMM yyyy` and locale: `en`\"},"
                + " {\"field\": \"dueOn\", \"message\": \"Failed to convert value;"
                + " @DateTimeFormat(pattern='dd/MM/yyyy')\"},"
                + " {\"field\": \"name\", \"message\": \"must not be blank\"}]}";
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("fromDate", "2025-01-28");
        sent.put("dueOn", "2025-01-28");
        sent.put("name", "x");
        assertThat(OfferedValues.datePatterns(response, sent)).containsExactly(entry("fromDate", "dd MMMM yyyy"),
                entry("dueOn", "dd/MM/yyyy"));
    }

    @Test
    void offersANegatedBoundOnItsOwnSideAndNotOneBeyondIt() {
        final String response = "{\"errors\": [{\"parameterName\": \"term\", \"defaultUserMessage\": \"The"
                + " parameter `term` must not be greater than 100\"}]}";
        assertThat(OfferedValues.of(response, sent("term", "500"))).containsEntry("term", new LinkedHashSet<>(
                Collections.singletonList("100")));
    }
}
