package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Each field a try sent is shown with its rules, where each was read, and whether it was met")
class RulesShownTest {

    @Test
    @DisplayName("A value that breaks a rule shows it unmet beside the rules it meets; a field with none isn't shown")
    void showsEachRuleWithWhetherTheValueSentMetIt() {
        assertThat(RulesShown.of(modelOfTerm(), Map.of("term", "90", "kind", "FIXED")))
                .containsExactly(Map.entry("term", List.of(
                        Map.of("keyword", "maximum", "values", List.of("12"), "evidence", "BYTECODE",
                                "where", "a.TermValidator.check", "met", false),
                        Map.of("keyword", "minimum", "values", List.of("1"), "evidence", "API_DOCUMENT",
                                "where", "POST /loans", "when", "kind in [FIXED]", "met", true))));
    }

    private static CreateRules modelOfTerm() {
        final CreateRules model = new CreateRules();
        model.add(List.of(
                Rule.builder()
                        .path("term")
                        .keyword("maximum")
                        .values(List.of("12"))
                        .evidence(Evidence.BYTECODE)
                        .where("a.TermValidator.check")
                        .build(),
                Rule.builder()
                        .path("term")
                        .keyword("minimum")
                        .values(List.of("1"))
                        .evidence(Evidence.API_DOCUMENT)
                        .where("POST /loans")
                        .when(new Condition("kind", List.of("FIXED")))
                        .build()));
        return model;
    }

    @Test
    @DisplayName("A field sent that the code doesn't take shows that rule unmet")
    void showsAFieldTheCodeDoesNotTakeAsUnmet() {
        final CreateRules model = new CreateRules();
        model.add(List.of(Rule.builder()
                .path("fee")
                .kind(Kinds.NOT_TAKEN)
                .values(List.of())
                .evidence(Evidence.BYTECODE)
                .where("a.Loans.create")
                .build()));

        assertThat(RulesShown.of(model, Map.of("fee", "3")).get("fee"))
                .extracting(shown -> shown.get("met"))
                .containsExactly(false);
    }
}
