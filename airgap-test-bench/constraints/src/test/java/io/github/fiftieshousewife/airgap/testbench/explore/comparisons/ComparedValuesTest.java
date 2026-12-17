package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// Each comparison a try's request met gives its field the values the code compared it with: a field found by the
// value only it was sent, or by the getter the code read it by; the constants an enum or a set holds; each place of an
// array; the other value of a boolean. Nothing from a list's size, and never the value sent
class ComparedValuesTest {

    private static final Set<String> NAMES = new HashSet<>(Arrays.asList("transactionProcessingStrategyCode",
            "active", "entityId", "type", "rules"));

    @Test
    void givesEachFieldTheValuesTheCodeComparedItWith() {
        assertThat(ComparedValues.of(Arrays.asList(
                compared("equals", "strategyCode", "standard-strategy", "advanced-payment-allocation-strategy"),
                compared("branch", "isActive", "false"),
                new Comparison("index", "values", Arrays.asList("8803199", "2"), Collections.emptyList(), Outcome.NONE),
                new Comparison("valueOf", null, Arrays.asList(null, "AB12"), Arrays.asList("LOAN", "CLIENT"),
                        Outcome.NONE),
                compared("ints", "size", "1", "12")), body(), NAMES))
                .containsExactly(
                        Map.entry("transactionProcessingStrategyCode",
                                List.of("advanced-payment-allocation-strategy")),
                        Map.entry("active", List.of("true")),
                        Map.entry("entityId", List.of("0", "1")),
                        Map.entry("type", List.of("LOAN", "CLIENT")));
    }

    private static Map<String, String> body() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("transactionProcessingStrategyCode", "standard-strategy");
        body.put("active", "false");
        body.put("entityId", "8803199");
        body.put("type", "AB12");
        body.put("rules[0].order", "1");
        return body;
    }

    private static Comparison compared(final String kind, final String read, final String... values) {
        return new Comparison(kind, read, Arrays.asList(values), Collections.emptyList(), Outcome.NONE);
    }
}
