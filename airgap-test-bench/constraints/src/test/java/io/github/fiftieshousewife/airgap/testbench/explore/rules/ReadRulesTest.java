package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.Comparison;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.Outcome;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.TriedComparisons;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Each source's findings as rules: a try's comparisons as a closed set or values to try for each field's whole path,
// so two nested fields with the same last part stay apart, and a field's declared constraints as one rule for each
class ReadRulesTest {

    private static Comparison equalsOf(final String read, final String sent, final String wanted) {
        return new Comparison("equals", read, Arrays.asList(sent, wanted), Collections.emptyList(), Outcome.NONE);
    }

    private static Rule examplesOf(final String path, final String... values) {
        return Rule.builder().fieldPath(path).keyword("examples").values(List.of(values)).source(RuleSource.COMPARISON)
                .readAt("r-1").build();
    }

    @Test
    void keepsTwoNestedFieldsWithTheSameLastPartApart() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("loan.type", "m-1");
        body.put("charge.type", "m-2");
        assertThat(compared(List.of(equalsOf(null, "m-1", "LOAN"), equalsOf(null, "m-2", "FEE")), body))
                .containsExactly(examplesOf("loan.type", "LOAN"), examplesOf("charge.type", "FEE"));
    }

    @Test
    void findsAFieldByItsGetterOnlyWhenOneFieldHasThatName() {
        final Map<String, String> body = Map.of("loan.rank", "1", "code", "1");
        assertThat(compared(List.of(equalsOf("getRank", "1", "2")), body))
                .containsExactly(examplesOf("loan.rank", "2"));
    }

    @Test
    void findsNoFieldByAGetterTwoFieldsAreNamedAs() {
        final Map<String, String> body = Map.of("loan.rank", "1", "fee.rank", "1");
        assertThat(compared(List.of(equalsOf("getRank", "1", "2")), body)).isEmpty();
    }

    @Test
    void readsAClosedSetWholeAndOtherComparisonsAsValuesToTry() {
        final Map<String, String> body = Map.of("code", "m-1", "active", "true", "count", "m-3", "frequency", "m-4");
        assertThat(compared(List.of(
                new Comparison("valueOf", null, List.of("m-4"), List.of("DAILY", "WEEKLY"), Outcome.NONE),
                new Comparison("contains", null, List.of("m-1"), List.of("A", "m-1"), Outcome.NONE),
                new Comparison("branch", "isActive", List.of("true"), Collections.emptyList(), Outcome.NONE),
                new Comparison("ints", null, Arrays.asList("m-3", "10"), Collections.emptyList(),
                        Outcome.NONE)), body))
                .extracting(rule -> rule.getFieldPath().getText(), Rule::getKeyword, Rule::getValues).containsExactly(
                        tuple("frequency", "enum", List.of("DAILY", "WEEKLY")),
                        tuple("code", "examples", List.of("A", "m-1")),
                        tuple("active", "enum", List.of("true", "false")),
                        tuple("count", "examples", List.of("10")));
    }

    @Test
    void givesClassFilesValuesToEachPathWithThatLastPart() {
        final Rule about = Rule.builder().fieldPath("").keyword("").source(RuleSource.BYTECODE).readAt("a.B:1").build();
        assertThat(ReadRules.byLastPart(Map.of("type", List.of("LOAN")), List.of("loan.type", "fee.type", "code"),
                about)).extracting(rule -> rule.getFieldPath().getText(), Rule::getKeyword, Rule::getValues)
                        .containsExactly(
                        tuple("loan.type", "examples", List.of("LOAN")),
                        tuple("fee.type", "examples", List.of("LOAN")));
    }

    @Test
    void readsAValidatorsChecksAsRulesOnTheFieldSentThatTheCodesNameFinds() {
        assertThat(ReadRules.checked(Map.of("$.frequency", new Declared(false, Map.of("maximum", "12"), List.of()),
                "missing", new Declared(true, Map.of(), List.of())), List.of("rule.frequency", "code"), "a.B"))
                .extracting(rule -> rule.getFieldPath().getText(), Rule::getKeyword, Rule::getValues, Rule::getSource)
                .containsExactly(tuple("rule.frequency", "maximum", List.of("12"), RuleSource.BYTECODE));
    }

    @Test
    void makesARuleOfEachDeclaredConstraint() {
        final Rule about = Rule.builder()
                .fieldPath("code")
                .keyword("")
                .source(RuleSource.BYTECODE)
                .readAt("a.B")
                .build();
        assertThat(ReadRules.declared(new Declared(true, Map.of("maxLength", "8"), List.of("A", "B")), about))
                .extracting(Rule::getKeyword, Rule::getValues).containsExactly(
                        tuple("required", List.of()),
                        tuple("maxLength", List.of("8")),
                        tuple("enum", List.of("A", "B")));
    }

    @Test
    @DisplayName("A field the code's set of names lacks is a notTaken rule, kept apart from values the code refuses")
    void readsAFieldTheCodeDoesNotTakeAsNotTaken() {
        final Map<String, String> body = Map.of("name", "a3k9", "legacyFee", "7");
        final List<String> taken = List.of("name", "frequency");
        assertThat(compared(List.of(new Comparison("contains", null, List.of("name"), taken, Outcome.NONE),
                new Comparison("contains", null, List.of("legacyFee"), taken, Outcome.NONE)), body))
                .extracting(rule -> rule.getFieldPath().getText(), Rule::getKeyword)
                .containsExactly(tuple("legacyFee", RuleKind.NOT_TAKEN.keyword()));
    }

    private static List<Rule> compared(final List<Comparison> comparisons, final Map<String, String> body) {
        return ReadRules.compared(TriedComparisons.of(comparisons), body, "r-1");
    }
}
