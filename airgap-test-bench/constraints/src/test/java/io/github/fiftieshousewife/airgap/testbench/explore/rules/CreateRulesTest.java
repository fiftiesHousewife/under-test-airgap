package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// For a field and a keyword the firmest source not refuted decides; sources of equal rank are combined, closed sets
// intersected and bounds the tighter; a rule under a condition holds only while the body meets it
class CreateRulesTest {

    private static final String TYPE = "loan.type";
    private static final Map<String, String> BODY = Map.of();

    private static Rule rule(final String keyword, final Evidence evidence, final String... values) {
        return Rule.builder().path(TYPE).keyword(keyword).values(List.of(values)).evidence(evidence).where("")
                .build();
    }

    @Test
    @DisplayName("Each addition that brings a rule or a value makes a new version; one that brings nothing new doesn't")
    void makesANewVersionOnlyForARuleOrValueItLacked() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.SQL, "A")));
        rules.add(List.of(rule("enum", Evidence.SQL, "A")));
        final int afterTheSame = rules.version();
        rules.add(List.of(rule("enum", Evidence.SQL, "B")));
        assertAll(() -> assertThat(afterTheSame).isEqualTo(1), () -> assertThat(rules.version()).isEqualTo(2));
    }

    @Test
    @DisplayName("Values to try make no version and judge no value, but are still offered")
    void keepsValuesToTryApartFromTheRules() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("examples", Evidence.COMPARISON, "LOAN")));
        assertAll(() -> assertThat(rules.version()).isZero(),
                () -> assertThat(rules.deciding(TYPE, BODY)).isEmpty(),
                () -> assertThat(rules.candidates(TYPE, BODY)).containsExactly("LOAN"));
    }

    private static Optional<List<String>> decided(final CreateRules rules, final String keyword,
            final Map<String, String> body) {
        return rules.decided(TYPE, keyword, body).map(Rule::getValues);
    }

    @Test
    void theFirmestSourceDecides() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.API_DOCUMENT, "A", "B"), rule("enum", Evidence.COMPARISON, "LOAN"),
                rule("enum", Evidence.MESSAGE, "X")));
        assertThat(decided(rules, "enum", BODY)).contains(List.of("LOAN"));
    }

    @Test
    void closedSetsOfEqualRankAreIntersected() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.BYTECODE, "A", "B", "C"), rule("enum", Evidence.SQL, "C", "B")));
        assertThat(decided(rules, "enum", BODY)).contains(List.of("B", "C"));
    }

    @Test
    void closedSetsWithNothingInCommonKeepTheFirstAndAreAConflict() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.BYTECODE, "A"), rule("enum", Evidence.SQL, "B")));
        assertAll(() -> assertThat(decided(rules, "enum", BODY)).contains(List.of("A")),
                () -> assertThat(rules.conflicts(List.of())).singleElement()
                        .satisfies(conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("B")));
    }

    @Test
    void boundsOfEqualRankTakeTheTighter() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("maxLength", Evidence.DATABASE_SCHEMA, "20"), rule("maxLength", Evidence.BYTECODE,
                "12"), rule("minimum", Evidence.BYTECODE, "1"), rule("minimum", Evidence.SQL, "5")));
        assertAll(() -> assertThat(decided(rules, "maxLength", BODY)).contains(List.of("12")),
                () -> assertThat(decided(rules, "minimum", BODY)).contains(List.of("5")));
    }

    @Test
    void aRuleUnderAConditionHoldsOnlyWhileTheBodyMeetsIt() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("required", Evidence.BYTECODE).toBuilder()
                .when(new Condition("loan.kind", List.of("FIXED"))).build()));
        assertAll(() -> assertThat(rules.decided(TYPE, "required", Map.of("loan.kind", "FIXED"))).isPresent(),
                () -> assertThat(rules.decided(TYPE, "required", Map.of("loan.kind", "FLAT"))).isEmpty());
    }

    @Test
    void aRuleReadTwiceIsKeptOnce() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.SQL, "A")));
        rules.add(List.of(rule("enum", Evidence.SQL, "A"), rule("enum", Evidence.BYTECODE, "A", "B")));
        assertAll(() -> assertThat(decided(rules, "enum", BODY)).contains(List.of("A")),
                () -> assertThat(rules.conflicts(List.of())).isEmpty());
    }

    @Test
    void joinsWhatOneSourceReadOfAFieldOverSeveralTries() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("enum", Evidence.COMPARISON, "A", "B")));
        rules.add(List.of(rule("enum", Evidence.COMPARISON, "C")));
        assertThat(decided(rules, "enum", BODY)).contains(List.of("A", "B", "C"));
    }

    @Test
    @DisplayName("The closed set's values the code also knows come first, then the rest of the set, then the others")
    void offersTheClosedSetThenTheValuesToTryOfEverySourceOfThatRank() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("examples", Evidence.BYTECODE, "B", "X"), rule("enum", Evidence.COMPARISON, "A", "B"),
                rule("examples", Evidence.COMPARISON, "Y")));
        assertThat(rules.candidates(TYPE, BODY)).containsExactly("B", "A", "X", "Y");
    }

    @Test
    @DisplayName("A value to try that the body holds is offered no more once a closed set leaves it out")
    void leavesOutTheValueHeldWhenAClosedSetLeavesItOut() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("examples", Evidence.COMPARISON, "X"), rule("enum", Evidence.COMPARISON, "A", "B")));
        assertThat(rules.candidates(TYPE, Map.of(TYPE, "X"))).containsExactly("A", "B");
    }

    @Test
    void givesEachFieldTheLimitsThatDecideItsValueButNotItsSetsOrWhetherItIsRequired() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(rule("maxLength", Evidence.BYTECODE, "12"), rule("maxLength", Evidence.API_DOCUMENT, "40"),
                rule("enum", Evidence.BYTECODE, "A"), rule("required", Evidence.BYTECODE)));
        assertThat(rules.limitsByPath(List.of(TYPE, "other"), BODY))
                .containsExactly(Map.entry(TYPE, Map.of("maxLength", "12")));
    }

    @Test
    void decidesNothingForAFieldWithNoRule() {
        assertThat(new CreateRules().decided(TYPE, "enum", BODY)).isEmpty();
    }
}
