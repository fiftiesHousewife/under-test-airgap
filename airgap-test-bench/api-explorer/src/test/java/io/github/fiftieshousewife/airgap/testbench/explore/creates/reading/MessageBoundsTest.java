package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MessageBoundsTest {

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
