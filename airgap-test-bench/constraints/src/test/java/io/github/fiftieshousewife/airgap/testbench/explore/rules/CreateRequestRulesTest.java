package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// For a field and a keyword the firmest source not refuted decides; sources of equal rank are combined, closed sets
// intersected and bounds the tighter; a rule under a condition holds only while the body meets it
class CreateRequestRulesTest {

    private static final FieldPath TYPE = FieldPath.of("loan.type");
    private static final Map<String, String> BODY = Map.of();

    private static Rule rule(final String keyword, final RuleSource evidence, final String... values) {
        return Rule.builder().fieldPath(TYPE).keyword(keyword).values(List.of(values)).source(evidence).readAt("")
                .build();
    }

    @Test
    @DisplayName("Each addition that brings a rule or a value makes a new version; one that brings nothing new doesn't")
    void makesANewVersionOnlyForARuleOrValueItLacked() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.SQL, "A")));
        rules.add(List.of(rule("enum", RuleSource.SQL, "A")));
        final int afterTheSame = rules.version();
        rules.add(List.of(rule("enum", RuleSource.SQL, "B")));
        assertAll(() -> assertThat(afterTheSame).isEqualTo(1), () -> assertThat(rules.version()).isEqualTo(2));
    }

    @Test
    @DisplayName("Values to try make no version and judge no value, but are still offered")
    void keepsValuesToTryApartFromTheRules() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("examples", RuleSource.COMPARISON, "LOAN")));
        assertAll(() -> assertThat(rules.version()).isZero(),
                () -> assertThat(rules.effectiveRules(TYPE, RequestValues.of(BODY))).isEmpty(),
                () -> assertThat(rules.candidates(TYPE, RequestValues.of(BODY))).containsExactly("LOAN"));
    }

    private static Optional<List<String>> effectiveRule(final CreateRequestRules rules, final RuleKind kind,
            final Map<String, String> body) {
        return rules.effectiveRule(TYPE, kind, RequestValues.of(body)).map(Rule::getValues);
    }

    @Test
    void theFirmestSourceDecides() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.API_DOCUMENT, "A", "B"), rule("enum", RuleSource.COMPARISON, "LOAN"),
                rule("enum", RuleSource.MESSAGE, "X")));
        assertThat(effectiveRule(rules, RuleKind.ENUM, BODY)).contains(List.of("LOAN"));
    }

    @Test
    void closedSetsOfEqualRankAreIntersected() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.BYTECODE, "A", "B", "C"), rule("enum", RuleSource.SQL, "C", "B")));
        assertThat(effectiveRule(rules, RuleKind.ENUM, BODY)).contains(List.of("B", "C"));
    }

    @Test
    void closedSetsWithNothingInCommonKeepTheFirstAndAreAConflict() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.BYTECODE, "A"), rule("enum", RuleSource.SQL, "B")));
        assertAll(() -> assertThat(effectiveRule(rules, RuleKind.ENUM, BODY)).contains(List.of("A")),
                () -> assertThat(rules.conflicts(List.of())).singleElement()
                        .satisfies(conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("B")));
    }

    @Test
    void boundsOfEqualRankTakeTheTighter() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("maxLength", RuleSource.DATABASE_SCHEMA, "20"), rule("maxLength", RuleSource.BYTECODE,
                "12"), rule("minimum", RuleSource.BYTECODE, "1"), rule("minimum", RuleSource.SQL, "5")));
        assertAll(() -> assertThat(effectiveRule(rules, RuleKind.MAX_LENGTH, BODY)).contains(List.of("12")),
                () -> assertThat(effectiveRule(rules, RuleKind.MINIMUM, BODY)).contains(List.of("5")));
    }

    @Test
    void aRuleUnderAConditionHoldsOnlyWhileTheBodyMeetsIt() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("required", RuleSource.BYTECODE).toBuilder()
                .onlyWhen(new Condition("loan.kind", List.of("FIXED"))).build()));
        assertAll(
                () -> assertThat(rules.effectiveRule(TYPE, RuleKind.REQUIRED, RequestValues.of(Map.of("loan.kind",
                        "FIXED"))))
                        .isPresent(),
                () -> assertThat(rules.effectiveRule(TYPE, RuleKind.REQUIRED, RequestValues.of(Map.of("loan.kind",
                        "FLAT"))))
                        .isEmpty());
    }

    @Test
    void aRuleReadTwiceIsKeptOnce() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.SQL, "A")));
        rules.add(List.of(rule("enum", RuleSource.BYTECODE, "A", "B"), rule("enum", RuleSource.SQL, "A")));
        assertAll(() -> assertThat(effectiveRule(rules, RuleKind.ENUM, BODY)).contains(List.of("A")),
                () -> assertThat(rules.conflicts(List.of())).isEmpty());
    }

    @Test
    void joinsWhatOneSourceReadOfAFieldOverSeveralTries() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("enum", RuleSource.COMPARISON, "A", "B")));
        rules.add(List.of(rule("enum", RuleSource.COMPARISON, "C")));
        assertThat(effectiveRule(rules, RuleKind.ENUM, BODY)).contains(List.of("A", "B", "C"));
    }

    @Test
    @DisplayName("The closed set's values the code also knows come first, then the rest of the set, then the others")
    void offersTheClosedSetThenTheValuesToTryOfEverySourceOfThatRank() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("examples", RuleSource.BYTECODE, "B", "X"), rule("enum", RuleSource.COMPARISON, "A",
                "B"),
                rule("examples", RuleSource.COMPARISON, "Y")));
        assertThat(rules.candidates(TYPE, RequestValues.of(BODY))).containsExactly("B", "A", "X", "Y");
    }

    @Test
    @DisplayName("A value to try that the body holds is offered no more once a closed set leaves it out")
    void leavesOutTheValueHeldWhenAClosedSetLeavesItOut() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("examples", RuleSource.COMPARISON, "X"), rule("enum", RuleSource.COMPARISON, "A", "B")));
        assertThat(rules.candidates(TYPE, RequestValues.none().with(TYPE, "X"))).containsExactly("A", "B");
    }

    @Test
    void givesEachFieldTheLimitsThatDecideItsValueButNotItsSetsOrWhetherItIsRequired() {
        final CreateRequestRules rules = new CreateRequestRules();
        rules.add(List.of(rule("maxLength", RuleSource.BYTECODE, "12"), rule("maxLength", RuleSource.API_DOCUMENT,
                "40"),
                rule("enum", RuleSource.BYTECODE, "A"), rule("required", RuleSource.BYTECODE)));
        assertThat(Rule.limitsOf(rules.effectiveRules(TYPE, RequestValues.of(BODY))))
                .containsExactly(Map.entry("maxLength", "12"));
    }

    @Test
    void decidesNothingForAFieldWithNoRule() {
        assertThat(new CreateRequestRules().effectiveRule(TYPE, RuleKind.ENUM, RequestValues.of(BODY))).isEmpty();
    }
}
