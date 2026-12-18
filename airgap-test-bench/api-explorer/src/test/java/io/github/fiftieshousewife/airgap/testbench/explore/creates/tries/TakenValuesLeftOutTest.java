package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TakenValuesTest.closedSet;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TakenValuesTest.fieldsOf;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A field left out and asked for again is offered the value it was left out with")
class TakenValuesLeftOutTest {

    @Test
    @DisplayName("A field left out after it was sent its example is offered that example again, not its set's first")
    void offersAFieldLeftOutTheExampleItWasSentBefore() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(closedSet("locale", "aa", "ab", "en", "eo")));
        final BodyValues values = BodyValues.of(Map.of("locale", "string"), model);
        values.sent("locale", "en");

        assertThat(new TakenValues(fieldsOf(field("locale", "string", "en")), values)
                        .offers(Map.of(), TryOutcome.builder().build()))
                .containsOnly(Map.entry("locale", "en"));
    }
}
