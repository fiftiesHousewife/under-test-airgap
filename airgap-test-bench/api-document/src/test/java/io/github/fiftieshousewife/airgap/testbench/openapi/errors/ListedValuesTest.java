package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ListedValuesTest {

    @Test
    @DisplayName("A closed set is the values a message lists or a list among its arguments")
    void readsTheValuesListed() {
        final String response = "{\"errors\": [{\"parameterName\": \"role\", \"defaultUserMessage\": \"The parameter"
                + " `role` must be one of [ PAYER ] .\", \"args\": [{\"value\": \"PAYEE\"}, {\"value\": [\"PAYER\"]}]},"
                + " {\"parameterName\": \"kind\", \"defaultUserMessage\": \"Allowed values are listed\","
                + " \"args\": [{\"value\": 9},"
                + " {\"value\": [1, 2]}]}]}";
        assertThat(ListedValues.of(response, Map.of("role", "PAYEE", "kind", "9")))
                .isEqualTo(Map.of("role", Set.of("PAYER"), "kind", Set.of("1", "2")));
    }

    @Test
    @DisplayName("A bound, a lone argument, or a list in an error that lists no allowed values gives no closed set")
    void readsNoClosedSetFromABound() {
        final String response = "{\"errors\": [{\"parameterName\": \"rate\", \"defaultUserMessage\": \"The parameter"
                + " `rate` must be greater than or equal to 0.\", \"args\": [{\"value\": -0.1}, {\"value\": 0}]},"
                + " {\"parameterName\": \"ids\", \"defaultUserMessage\": \"Clients not found\", \"args\":"
                + " [{\"value\": [5, 7]}]}]}";
        assertThat(ListedValues.of(response, Map.of("rate", "-0.1", "ids", "5"))).isEmpty();
    }
}
