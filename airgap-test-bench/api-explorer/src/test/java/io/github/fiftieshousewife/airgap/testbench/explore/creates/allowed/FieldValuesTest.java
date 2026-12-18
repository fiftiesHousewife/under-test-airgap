package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Each value a field is sent meets every rule the model decides for it")
class FieldValuesTest {

    private static final String TERM = "loan.term";
    private static final Map<String, String> BODY = Map.of("loan.kind", "FLOAT");

    static Rule rule(final String keyword, final String... values) {
        return Rule.builder()
                .fieldPath(TERM)
                .keyword(keyword)
                .values(List.of(values))
                .source(RuleSource.BYTECODE)
                .readAt("")
                .build();
    }

    private static Rule documented(final String keyword, final String value) {
        return rule(keyword, value).toBuilder().source(RuleSource.API_DOCUMENT).build();
    }

    static FieldValues valuesOf(final Rule... rules) {
        return typed(Map.of(), rules);
    }

    private static FieldValues typed(final Map<String, String> types, final Rule... rules) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(rules));
        return new FieldValues(model, types);
    }

    @Test
    @DisplayName("A value proposed that meets every rule is sent as it is, so a marker still shows where it went")
    void keepsAProposedValueThatMeetsEveryRule() {
        assertThat(valuesOf(rule("minimum", "1"), rule("maxLength", "9")).chosen(TERM, "4417", BODY)).contains("4417");
    }

    @Test
    @DisplayName("A value outside the closed set is replaced by the first value of the set that meets the other rules")
    void choosesTheFirstCandidateMeetingEveryRule() {
        assertThat(valuesOf(rule("enum", "0", "5", "20"), rule("minimum", "1"), rule("maximum", "12"))
                .chosen(TERM, "4417", BODY)).contains("5");
    }

    @Test
    @DisplayName("A candidate already sent isn't chosen again")
    void skipsACandidateAlreadySent() {
        final FieldValues values = valuesOf(rule("enum", "1", "2", "3"));
        values.sent(TERM, "1");
        assertThat(values.chosen(TERM, "9", BODY)).contains("2");
    }

    @Test
    @DisplayName("With no candidates, a number out of bounds is fitted to them and text too long is cut")
    void fitsToBoundsAndLengths() {
        assertAll(
                () -> assertThat(valuesOf(rule("maximum", "12")).chosen(TERM, "4417", BODY)).contains("12"),
                () -> assertThat(valuesOf(rule("minimum", "1")).chosen(TERM, "0", BODY)).contains("1"),
                () -> assertThat(valuesOf(rule("maxLength", "3")).chosen(TERM, "abcdef", BODY))
                        .hasValueSatisfying(value -> assertThat(value).hasSizeLessThanOrEqualTo(3)));
    }

    @Test
    @DisplayName("A value the code refuses, with nothing else to send, is replaced by the next one")
    void replacesARefusedValue() {
        assertThat(valuesOf(rule("not", "0")).chosen(TERM, "0", Map.of(TERM, "0"))).contains("1");
    }

    @Test
    @DisplayName("A rule under a condition on another field shapes the value only while the body meets the condition")
    void appliesARuleUnderAConditionOnlyWhenItHolds() {
        final FieldValues values = valuesOf(rule("minimum", "10").toBuilder()
                .onlyWhen(new Condition("loan.kind", List.of("FIXED"))).build());
        assertAll(
                () -> assertThat(values.chosen(TERM, "3", Map.of("loan.kind", "FIXED"))).contains("10"),
                () -> assertThat(values.chosen(TERM, "3", BODY)).contains("3"));
    }

    @Test
    @DisplayName("No value is given where none is known to meet every rule, nor where none is proposed or listed")
    void givesNoneWhereNoValueIsKnownToMeetTheRules() {
        assertAll(
                () -> assertThat(valuesOf(rule("pattern", "^\\d{4}-\\d{2}$")).chosen(TERM, "ab12", BODY)).isEmpty(),
                () -> assertThat(valuesOf().chosen(TERM, null, BODY)).isEmpty(),
                () -> assertThat(valuesOf(rule("enum", "A")).chosen(TERM, null, BODY)).contains("A"));
    }

    @Test
    @DisplayName("Digits sent to a text field are fitted to its lengths as text, not to bounds as a number")
    void fitsDigitsInATextFieldByItsLengths() {
        final Map<String, String> text = Map.of(TERM, "string");
        assertAll(
                () -> assertThat(typed(text, rule("maxLength", "10")).chosen(TERM, "70412345678901", BODY))
                        .hasValueSatisfying(value -> assertThat(value).hasSizeLessThanOrEqualTo(10)),
                () -> assertThat(typed(text, rule("minLength", "4")).chosen(TERM, "12", BODY))
                        .hasValueSatisfying(value -> assertThat(value).hasSizeGreaterThanOrEqualTo(4)));
    }

    @Test
    @DisplayName("Where no value meets the weaker sources' rules too, the closed set the code holds decides")
    void letsTheFirmestEvidenceDecideWhereTheSourcesDisagree() {
        assertThat(valuesOf(rule("enum", "USD", "EUR"), documented("maxLength", "2")).chosen(TERM, "4417", BODY))
                .contains("USD");
    }

    @Test
    @DisplayName("A value proposed that the code refuses isn't sent, whatever value the body held before")
    void sendsNoValueTheCodeRefuses() {
        assertThat(valuesOf(rule("not", "0")).sendable(TERM, "0", Map.of(TERM, "4417")))
                .hasValueSatisfying(value -> assertThat(value).isNotEqualTo("0"));
    }

    @Test
    @DisplayName("With no candidates the value proposed is sent as it is; once every candidate was sent, none is")
    void sendsTheProposedValueOnlyWhereThereAreNoCandidates() {
        final FieldValues listed = valuesOf(rule("enum", "A"), rule("pattern", "^[0-9]+$"));
        listed.sent(TERM, "A");
        assertAll(
                () -> assertThat(valuesOf(rule("pattern", "^\\d{4}-\\d{2}$")).sendable(TERM, "ab12", BODY))
                        .contains("ab12"),
                () -> assertThat(listed.sendable(TERM, "ab12", BODY)).isEmpty());
    }

    @Test
    @DisplayName("A number sent to a field the document types as text is brought into the code's bounds as a number")
    void fitsANumberInATextFieldToItsBounds() {
        assertThat(typed(Map.of(TERM, "string"), rule("maximum", "36")).chosen(TERM, "6037", BODY))
                .hasValueSatisfying(value -> assertThat(Integer.parseInt(value)).isBetween(0, 36));
    }

    @Test
    @DisplayName("A field of a type other than text, a number or a boolean isn't offered a closed set's names")
    void offersNoConstantNameToADateField() {
        assertThat(typed(Map.of(TERM, "date"), rule("enum", "ACTIVE")).chosen(TERM, "2026-12-17", BODY))
                .isEmpty();
    }
}
