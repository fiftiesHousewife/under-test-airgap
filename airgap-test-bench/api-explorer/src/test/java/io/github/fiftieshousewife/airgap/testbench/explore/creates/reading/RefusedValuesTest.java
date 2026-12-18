package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A value the code refuses reaches the next try through the create's model")
class RefusedValuesTest {

    private static Rule refusedKind() {
        return Rule.builder().fieldPath("kind").keyword("not").values(Set.of("0")).source(RuleSource.BYTECODE)
                .readAt("a.Validator.check").build();
    }

    @Test
    @DisplayName("A value the code refuses leaves its field in the body, and out of the values offered it")
    void keepsAFieldWhoseValueTheCodeRefuses() {
        final CreateTries tries = tries(fields(field("kind", "integer", "0")));
        final Rule refused = refusedKind();
        final Rule offered = refused.toBuilder().keyword("examples").values(Set.of("0", "2")).build();

        final TryOutcome next = new TriedRules(tries.model(), "POST /loans",
                (ignored, ignoredPaths) -> List.of(refused, offered)).added(TryOutcome.builder().status(400)
                .text("{}").build(), Map.of(), tries);

        assertAll(
                () -> assertThat(next.getNotTaken()).isEmpty(),
                () -> assertThat(tries.model().candidates(FieldPath.of("kind"), RequestValues.of(tries.body())))
                        .containsExactly("2"));
    }

    @Test
    @DisplayName("A whole number the code refuses, with no other value to send, is offered the next one")
    void offersTheNextNumberInPlaceOfOneRefused() {
        final CreateTries tries = tries(fields(field("kind", "integer", "0")));
        final Rule refused = refusedKind();

        new TriedRules(tries.model(), "POST /loans", (ignored, ignoredPaths) -> List.of(refused))
                .added(TryOutcome.builder().status(400).text("{}").build(), Map.of(), tries);

        assertThat(tries.model().candidates(FieldPath.of("kind"), RequestValues.of(tries.body()))).containsExactly("1");
    }
}
