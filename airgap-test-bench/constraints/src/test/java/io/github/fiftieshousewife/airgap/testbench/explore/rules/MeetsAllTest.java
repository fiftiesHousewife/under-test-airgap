package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A value meets every rule the model decides for its field, or it doesn't")
class MeetsAllTest {

    private static final FieldPath RATE = FieldPath.of("loan.rate");
    private static final RequestValues BODY = RequestValues.of(Map.of("loan.kind", "FLOAT"));

    private static Rule rule(final String keyword, final String... values) {
        return Rule.builder().fieldPath(RATE).keyword(keyword).values(List.of(values)).source(RuleSource.BYTECODE)
                .readAt("").build();
    }

    private static CreateRequestRules modelOf(final Rule... rules) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(rules));
        return model;
    }

    @Test
    @DisplayName("Each kind of rule turns away a value that breaks it and takes one that meets it")
    void judgesEachKindOfRule() {
        assertAll(
                () -> assertThat(new MeetsAll(modelOf(rule("not", "0"))).of(RATE, "0", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("not", "0"))).of(RATE, "3", BODY)).isTrue(),
                () -> assertThat(new MeetsAll(modelOf(rule("enum", "1", "2"))).of(RATE, "3", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("enum", "1", "2"))).of(RATE, "2", BODY)).isTrue(),
                () -> assertThat(new MeetsAll(modelOf(rule("minimum", "1"))).of(RATE, "0", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("maximum", "12"))).of(RATE, "13", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("maxLength", "3"))).of(RATE, "abcd", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("minLength", "2"))).of(RATE, "a", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("pattern", "^[A-Z]+$"))).of(RATE, "ab", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("type", "integer"))).of(RATE, "ab", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(modelOf(rule("type", "integer"))).of(RATE, "7", BODY)).isTrue());
    }

    @Test
    @DisplayName("A value must meet all the rules at once, not just one")
    void needsEveryRuleMet() {
        final CreateRequestRules model = modelOf(rule("minimum", "1"), rule("maximum", "12"), rule("not", "5"));
        assertAll(
                () -> assertThat(new MeetsAll(model).of(RATE, "5", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(model).of(RATE, "13", BODY)).isFalse(),
                () -> assertThat(new MeetsAll(model).of(RATE, "6", BODY)).isTrue());
    }

    @Test
    @DisplayName("A rule under a condition on another field is judged only while the body meets the condition")
    void judgesARuleUnderAConditionOnlyWhenItHolds() {
        final CreateRequestRules model = modelOf(rule("minimum", "10").toBuilder()
                .onlyWhen(new Condition("loan.kind", List.of("FIXED"))).build());
        assertAll(
                () -> assertThat(new MeetsAll(model).of(RATE, "3", RequestValues.of(Map.of("loan.kind", "FIXED"))))
                        .isFalse(),
                () -> assertThat(new MeetsAll(model).of(RATE, "3", BODY)).isTrue());
    }

    @Test
    @DisplayName("Rules about the field rather than its value, and a pattern that can't be read, turn no value away")
    void letsRulesAboutTheFieldPass() {
        final CreateRequestRules model = modelOf(
                rule("required", "true"),
                rule(RuleKind.NOT_TAKEN.keyword(), "x"),
                rule("examples", "9"),
                rule("pattern", "[unclosed"));
        assertThat(new MeetsAll(model).of(RATE, "x", BODY)).isTrue();
    }

    @Test
    @DisplayName("A field with no rules takes any value")
    void takesAnyValueWithNoRules() {
        assertThat(new MeetsAll(new CreateRequestRules()).of(RATE, "anything", BODY)).isTrue();
    }
}
