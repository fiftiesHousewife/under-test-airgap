package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExamplesTest {

    @Test
    @DisplayName("The API document's example for an endpoint's body is made from its schema")
    void makesTheExampleFromTheSchema() {
        assertThat(Json.write(Examples.example(loan("{\"id\":{\"example\":1}}"), "/loans")))
                .isEqualTo("{\"amount\":100,\"lines\":[{\"id\":1}]}");
    }

    @Test
    @DisplayName("A list whose item has no example in any field is left out, not sent as a list of one empty object")
    void leavesOutAListOfAnItemWithNoExamples() {
        assertThat(Json.write(Examples.example(loan("{\"id\":{\"type\":\"integer\"}}"), "/loans")))
                .isEqualTo("{\"amount\":100}");
    }

    private static Object loan(final String lineProperties) {
        return Json.parse(String.format(Locale.ROOT, "{\"paths\":{\"/loans\":{\"post\":{\"requestBody\":{\"content\":"
                + "{\"application/json\":{\"schema\":{\"$ref\":\"#/components/schemas/Loan\"}}}}}}},"
                + "\"components\":{\"schemas\":{\"Loan\":{\"properties\":{"
                + "\"amount\":{\"type\":\"number\",\"example\":100},"
                + "\"lines\":{\"type\":\"array\",\"items\":{\"properties\":%s}},"
                + "\"note\":{\"type\":\"string\"}}}}}}", lineProperties));
    }
}
