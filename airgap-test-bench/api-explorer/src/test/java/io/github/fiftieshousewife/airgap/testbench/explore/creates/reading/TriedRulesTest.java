package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// What the database's CHECK clauses allow, read by the value a column was bound, reaches the next try as the values
// and limits of the field sent that value
class TriedRulesTest {

    @Test
    void givesTheFieldSentARejectedValueWhatTheCheckOnItsColumnAllows() {
        final CreateTries tries = tries(fields(field("kind", "string", "PERSONAL"), field("term", "integer", "40")));
        final TryOutcome read = TryOutcome.builder().status(400).text("{}").checkedValues(Map.of(
                "PERSONAL", new Declared(false, Map.of(), List.of("BUSINESS", "FARM")),
                "40", new Declared(false, Map.of("minimum", "1", "maximum", "12"), List.of()))).build();

        final TryOutcome next = new TriedRules(new CreateRules(), "POST /loans", (ignored, ignoredPaths) -> List.of())
                .added(read, Map.of(), tries);

        assertAll(
                () -> assertThat(next.getCodeValues()).containsExactly(Map.entry("kind", List.of("BUSINESS", "FARM"))),
                () -> assertThat(next.getCodeChecks().get("term").getLimits())
                        .containsOnly(Map.entry("minimum", "1"), Map.entry("maximum", "12")),
                () -> assertThat(next.getCheckedValues()).isEmpty());
    }
}
