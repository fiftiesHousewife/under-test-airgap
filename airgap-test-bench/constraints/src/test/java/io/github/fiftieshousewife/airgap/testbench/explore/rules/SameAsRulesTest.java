package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Verdict;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SameAsRulesTest {

    @Test
    @DisplayName("A field that must equal another is offered the other's value, and meets the rule only with it")
    void offersTheValueOfTheFieldItMustEqual() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(Rule.builder().fieldPath("repeatPassword").keyword("sameAs").value("password")
                .source(RuleSource.COMPARISON).build()));
        final Map<String, String> body = Map.of("password", "agk2xp", "repeatPassword", "agq9ws");
        assertAll(
                () -> assertThat(rules.candidates(FieldPath.of("repeatPassword"), RequestValues.of(body)))
                        .containsExactly("agk2xp"),
                () -> assertThat(rules.effectiveRules(FieldPath.of("repeatPassword"), RequestValues.of(body)).stream()
                        .map(rule -> MeetsAll.verdict(rule, RequestValues.of(body))))
                        .containsExactly(Verdict.BREAKS));
    }

    private static Rule sameAs(final String path, final String other) {
        return Rule.builder()
                .fieldPath(path)
                .keyword("sameAs")
                .value(other)
                .source(RuleSource.BYTECODE)
                .readAt("a")
                .build();
    }

    private static CreateRequestRules equalOrClosed() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(sameAs("a", "b"), Rule.builder().fieldPath("a").keyword("enum").values(List.of("p", "q"))
                .source(RuleSource.BYTECODE).readAt("a").build()));
        return rules;
    }

    @Test
    @DisplayName("Of two fields each read as equal to the other, the first read decides, so they settle on one value")
    void keepsTheFirstOfTwoEqualitiesTurnedRound() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(sameAs("a", "b"), sameAs("b", "a")));
        final Map<String, String> body = Map.of("a", "x", "b", "y");
        assertAll(
                () -> assertThat(rules.candidates(FieldPath.of("a"), RequestValues.of(body))).startsWith("y"),
                () -> assertThat(rules.effectiveRule(FieldPath.of("b"), RuleKind.SAME_AS, RequestValues.of(body)))
                        .isEmpty());
    }

    @Test
    @DisplayName("A field that must equal another is offered its closed set after the other's value")
    void offersTheClosedSetAfterTheOtherFieldsValue() {
        assertThat(equalOrClosed().candidates(FieldPath.of("a"), RequestValues.of(Map.of("a", "x", "b", "q"))))
                .containsExactly("q", "p");
    }

    @Test
    @DisplayName("A field that must equal one the body doesn't send is offered its own candidates")
    void offersItsOwnCandidatesWhileTheOtherFieldIsNotSent() {
        assertThat(equalOrClosed().candidates(FieldPath.of("a"), RequestValues.of(Map.of("a", "x"))))
                .containsExactly("p", "q");
    }
}
