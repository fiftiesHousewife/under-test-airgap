package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EitherRequiredTest {

    @Test
    @DisplayName("Of two fields the body must hold at least one of, the one needed while the other is left out stays")
    void keepsOneOfTwoFieldsTheBodyMustHoldAtLeastOneOf() {
        final CreateTries tries = tries(fields(field("clientId", "integer", "1"), field("staffId", "integer", "2")));
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(Rule.builder().fieldPath("staffId").keyword("required").source(RuleSource.BYTECODE)
                .readAt("EmailValidator.validate").onlyWhen(Condition.notSent("clientId")).build()));

        final TryOutcome next = new TriedRules(model, "POST /email", (ignored, ignoredPaths) -> List.of())
                .added(TryOutcome.builder().status(400).text("{}").build(), Map.of(), tries);

        assertThat(next.getRequired()).containsExactly("staffId");
    }
}
