package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TakenValuesTest.fieldsOf;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TakenValuesTest.takenFrom;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("While a failure names fields, they are offered values, with any field whose value breaks a rule")
class TakenValuesNamedTest {

    private static Rule comparedWithTen() {
        return Rule.builder()
                .fieldPath("count")
                .keyword("examples")
                .values(List.of("10"))
                .source(RuleSource.COMPARISON)
                .readAt("4")
                .build();
    }

    @Test
    @DisplayName("A field whose value breaks a rule is offered one meeting it, though the failure names another field")
    void offersAFieldBreakingARuleAValueWhenTheFailureNamesAnother() {
        final Map<String, Field> fields = fieldsOf(
                field("name", "string", null),
                field("accountingRule", "integer", null));
        final Rule bound = Rule.builder()
                .fieldPath("accountingRule")
                .keyword("maximum")
                .values(List.of("3"))
                .source(RuleSource.BYTECODE)
                .readAt("a.Products.validate")
                .build();
        final TryOutcome namingName = TryOutcome.builder().text("The parameter `name` is invalid").build();

        assertThat(takenFrom(fields, bound).offers(Map.of("name", "agk2", "accountingRule", "6910597"), namingName))
                .hasEntrySatisfying("accountingRule", value -> assertThat(Integer.parseInt(value)).isBetween(0, 3));
    }

    @Test
    @DisplayName("A value the code compared but didn't refuse is kept while the failure names another field")
    void keepsAComparedValueWhileTheFailureNamesAnotherField() {
        final Map<String, Field> fields = fieldsOf(field("name", "string", null), field("count", "integer", null));
        final TryOutcome namingName = TryOutcome.builder().text("The parameter `name` is invalid").build();

        assertThat(takenFrom(fields, comparedWithTen()).offers(Map.of("name", "agk2", "count", "5"), namingName))
                .doesNotContainKey("count");
    }

    @Test
    @DisplayName("A field is never offered the value it holds, though the model holds none better")
    void offersNoFieldTheValueItHolds() {
        final Map<String, Field> fields = fieldsOf(field("count", "integer", null));
        final Rule compared = comparedWithTen();
        final Rule refused = compared.toBuilder().keyword("not").build();

        assertThat(takenFrom(fields, compared, refused).offers(Map.of("count", "11"), TryOutcome.builder().build()))
                .doesNotContainEntry("count", "11");
    }

    @Test
    @DisplayName("A value the field's closed set holds is kept, though the code's constants leave it out")
    void keepsAValueItsClosedSetHoldsOverTheCodesConstants() {
        final Map<String, Field> fields = fieldsOf(field("type", "string", null));
        final Rule constants = Rule.builder()
                .fieldPath("type")
                .keyword("examples")
                .values(List.of("CLIENT"))
                .source(RuleSource.BYTECODE)
                .readAt("a.Accounts.create")
                .build();
        final Rule closed = constants.toBuilder()
                .keyword("enum")
                .values(List.of("LOAN", "CLIENT"))
                .source(RuleSource.DATABASE_SCHEMA)
                .build();

        assertThat(takenFrom(fields, constants, closed).offers(Map.of("type", "LOAN"), TryOutcome.builder().build()))
                .doesNotContainKey("type");
    }

    @Test
    @DisplayName("A value the code found among the items it looked in is kept, though the failure names no field")
    void keepsAValueTheCodeFoundInItsLookup() {
        final Map<String, Field> fields = fieldsOf(field("locale", "string", null));
        final Rule lookedUp = comparedWithTen().toBuilder()
                .fieldPath("locale")
                .values(List.of("aa", "en", "fr"))
                .build();

        assertThat(takenFrom(fields, lookedUp).offers(Map.of("locale", "en"), TryOutcome.builder().build()))
                .doesNotContainKey("locale");
    }

    @Test
    @DisplayName("A field that must equal another is offered the other field's value")
    void offersAFieldTheValueOfTheFieldItMustEqual() {
        final Map<String, Field> fields = fieldsOf(field("password", "string", null),
                field("repeatPassword", "string", null));
        final Rule same = Rule.builder()
                .fieldPath("repeatPassword")
                .keyword("sameAs")
                .values(List.of("password"))
                .source(RuleSource.BYTECODE)
                .readAt("a.Users.changePassword")
                .build();

        assertThat(takenFrom(fields, same).offers(Map.of("password", "agk2xp", "repeatPassword", "agq9ws"),
                TryOutcome.builder().build())).containsEntry("repeatPassword", "agk2xp");
    }

    @Test
    @DisplayName("A date that doesn't parse with the pattern and locale sent is offered one that does, not a locale")
    void offersADateThatParsesAndKeepsTheLocale() {
        final Map<String, Field> fields = fieldsOf(field("validFrom", "string", "17 December 2026"),
                field("dateFormat", "string", "dd MMMM yyyy"), field("locale", "string", "en"));
        final Rule parsed = Rule.builder()
                .fieldPath("validFrom")
                .keyword("parsedWith")
                .values(List.of("dateFormat", "locale"))
                .source(RuleSource.API_DOCUMENT)
                .readAt("POST /standinginstructions")
                .build();
        final Rule documented = parsed.toBuilder().keyword("examples").values(List.of("17 December 2026")).build();

        assertThat(takenFrom(fields, parsed, documented).offers(Map.of("validFrom", "agacsw", "dateFormat",
                "dd MMMM yyyy", "locale", "en"), TryOutcome.builder().build()))
                .containsEntry("validFrom", "17 December 2026").doesNotContainKey("locale");
    }
}
