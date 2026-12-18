package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A rule the code holds between two fields acts only while the other field is sent")
class PairedFieldsTest {

    private static final Rule NOT_BESIDE_TEAM = Rule.builder()
            .fieldPath("clientId")
            .kind(RuleKind.NOT_TAKEN)
            .source(RuleSource.BYTECODE)
            .readAt("a.SmsValidator.validate")
            .onlyWhen(Condition.sent("teamId"))
            .build();
    private static final Rule ZONE_BESIDE_REPAYMENT = NOT_BESIDE_TEAM.toBuilder()
            .fieldPath("timeZone")
            .keyword("required")
            .onlyWhen(Condition.sent("repaymentEvery"))
            .build();

    private static final Rule TEAM_NOT_BESIDE_CLIENT = NOT_BESIDE_TEAM.toBuilder()
            .fieldPath("teamId")
            .onlyWhen(Condition.sent("clientId"))
            .build();

    private static TryOutcome after(final Field... sent) {
        return after(List.of(NOT_BESIDE_TEAM, ZONE_BESIDE_REPAYMENT), sent);
    }

    private static TryOutcome after(final List<Rule> rules, final Field... sent) {
        final CreateTries tries = tries(fields(sent));
        return new TriedRules(tries.model(), "POST /sms", (ignored, ignoredPaths) -> rules)
                .added(TryOutcome.builder().status(400).text("{}").build(), Map.of(), tries);
    }

    @Test
    @DisplayName("A field sent beside the one it can't go with is left out")
    void leavesOutAFieldSentBesideOneItCantGoWith() {
        assertThat(after(field("teamId", "integer", "1"), field("clientId", "integer", "1")).getNotTaken())
                .containsExactly("clientId");
    }

    @Test
    @DisplayName("A field sent without the one it can't go with is kept")
    void keepsAFieldSentAlone() {
        assertThat(after(field("clientId", "integer", "1"), field("message", "string", "a3k9")).getNotTaken())
                .isEmpty();
    }

    @Test
    @DisplayName("A field needed beside another is required while that one is sent, and only then")
    void requiresAFieldOnlyBesideTheOneThatNeedsIt() {
        assertThat(after(field("repaymentEvery", "integer", "1"), field("timeZone", "string", null)).getRequired())
                .contains("timeZone");
    }

    @Test
    @DisplayName("A field needed beside another isn't required while that one isn't sent")
    void leavesAFieldOptionalWithoutTheOneThatNeedsIt() {
        assertThat(after(field("message", "string", "a3k9"), field("timeZone", "string", null)).getRequired())
                .doesNotContain("timeZone");
    }

    @Test
    @DisplayName("Of two fields that can't go together, each held not taken beside the other, only one is left out")
    void leavesOutOneOfTwoFieldsThatCantGoTogether() {
        assertThat(after(List.of(NOT_BESIDE_TEAM, TEAM_NOT_BESIDE_CLIENT), field("clientId", "integer", "1"),
                field("teamId", "integer", "1")).getNotTaken()).hasSize(1);
    }

    @Test
    @DisplayName("In a chain, a field left out only while one that is itself left out is sent goes back in")
    void keepsAFieldWhoseBlockerIsLeftOut() {
        final Rule teamBesideZone = TEAM_NOT_BESIDE_CLIENT.toBuilder().onlyWhen(Condition.sent("timeZone")).build();
        assertThat(after(List.of(NOT_BESIDE_TEAM, teamBesideZone), field("clientId", "integer", "1"),
                field("teamId", "integer", "1"), field("timeZone", "string", "UTC")).getNotTaken())
                .containsExactly("teamId");
    }
}
