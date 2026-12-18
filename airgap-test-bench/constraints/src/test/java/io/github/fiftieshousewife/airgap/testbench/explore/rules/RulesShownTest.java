package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Each field a try sent is shown with its rules, where each was read, and whether it was met")
class RulesShownTest {

    @Test
    @DisplayName("A value that breaks a rule shows it unmet beside the rules it meets; a field with none isn't shown")
    void showsEachRuleWithWhetherTheValueSentMetIt() {
        assertThat(RulesShown.of(modelOfTerm(), RequestValues.of(Map.of("term", "90", "kind", "FIXED"))))
                .containsExactly(Map.entry("term", List.of(
                        Map.of("keyword", "maximum", "values", List.of("12"), "source", "BYTECODE",
                                "read_at", "a.TermValidator.check", "met", false),
                        Map.of("keyword", "minimum", "values", List.of("1"), "source", "API_DOCUMENT",
                                "read_at", "POST /loans", "only_when", "kind in [FIXED]", "met", true))));
    }

    private static CreateRequestRules modelOfTerm() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(
                Rule.builder()
                        .fieldPath("term")
                        .keyword("maximum")
                        .values(List.of("12"))
                        .source(RuleSource.BYTECODE)
                        .readAt("a.TermValidator.check")
                        .build(),
                Rule.builder()
                        .fieldPath("term")
                        .keyword("minimum")
                        .values(List.of("1"))
                        .source(RuleSource.API_DOCUMENT)
                        .readAt("POST /loans")
                        .onlyWhen(new Condition("kind", List.of("FIXED")))
                        .build()));
        return model;
    }

    @Test
    @DisplayName("A field sent that the code doesn't take shows that rule unmet")
    void showsAFieldTheCodeDoesNotTakeAsUnmet() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(Rule.builder()
                .fieldPath("fee")
                .kind(RuleKind.NOT_TAKEN)
                .values(List.of())
                .source(RuleSource.BYTECODE)
                .readAt("a.Loans.create")
                .build()));

        assertThat(RulesShown.of(model, RequestValues.of(Map.of("fee", "3"))).get("fee"))
                .extracting(shown -> shown.get("met"))
                .containsExactly(false);
    }
}
