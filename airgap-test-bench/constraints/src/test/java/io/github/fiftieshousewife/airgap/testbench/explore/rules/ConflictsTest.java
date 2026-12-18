package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static io.github.fiftieshousewife.airgap.testbench.explore.rules.ReferenceRules.model;
import static io.github.fiftieshousewife.airgap.testbench.explore.rules.ReferenceRules.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Where the database schema, the Java classes and the API document disagree on a field, the model holds"
        + " a conflict with the stricter rule first and a value only the looser takes")
class ConflictsTest {

    private static List<Conflict> conflicts(final Rule... rules) {
        return model(rules).conflicts(List.of());
    }

    @Test
    @DisplayName("A column shorter than the document allows: text of the document's length breaks it")
    void holdsTheShorterColumnStricterThanTheDocument() {
        assertThat(conflicts(rule("maxLength", RuleSource.DATABASE_SCHEMA, "3"),
                rule("maxLength", RuleSource.API_DOCUMENT, "5"))).singleElement().satisfies(
                        conflict -> assertThat(conflict.getStricter().getEvidence())
                                .isEqualTo(RuleSource.DATABASE_SCHEMA),
                        conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("xxxxx"));
    }

    @Test
    @DisplayName("A Java enum narrower than the document's: the document's value outside it breaks it")
    void holdsTheNarrowerClosedSetStricter() {
        assertThat(conflicts(rule("enum", RuleSource.API_DOCUMENT, "FLAT", "DECLINING", "BALLOON"),
                rule("enum", RuleSource.BYTECODE, "FLAT", "DECLINING"))).singleElement().satisfies(
                        conflict -> assertThat(conflict.getStricter().getEvidence()).isEqualTo(RuleSource.BYTECODE),
                        conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("BALLOON"));
    }

    @Test
    @DisplayName("A lower bound in the code above the document's: the document's bound breaks it")
    void holdsTheHigherLowerBoundStricter() {
        assertThat(conflicts(rule("minimum", RuleSource.API_DOCUMENT, "0"),
                rule("minimum", RuleSource.COMPARISON, "1"))).singleElement().satisfies(
                        conflict -> assertThat(conflict.getStricter().getEvidence()).isEqualTo(RuleSource.COMPARISON),
                        conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("0"));
    }

    @Test
    @DisplayName("A field the Java class requires and the document holds optional: leaving it out breaks it")
    void holdsAFieldRequiredByTheCodeAndOptionalInTheDocument() {
        assertThat(conflicts(rule("required", RuleSource.BYTECODE), rule("maxLength", RuleSource.API_DOCUMENT, "5")))
                .singleElement().satisfies(
                        conflict -> assertThat(conflict.getKeyword()).isEqualTo("required"),
                        conflict -> assertThat(conflict.getLooser().getValues()).containsExactly("false"),
                        conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).isEmpty());
    }

    @Test
    @DisplayName("A number in the Java class typed as text in the document: text that isn't a number breaks it")
    void holdsANumberTypeStricterThanText() {
        assertThat(conflicts(rule("type", RuleSource.API_DOCUMENT, "string"), rule("type", RuleSource.BYTECODE,
                "integer"))).singleElement().satisfies(
                        conflict -> assertThat(conflict.getStricter().getValues()).containsExactly("integer"),
                        conflict -> assertThat(conflict.valueOnlyTheLooserTakes()).contains("x"));
    }

    @Test
    @DisplayName("Sources that agree, a message, and a rule under a condition make no conflict")
    void holdsNoConflictWhereTheStatingSourcesAgree() {
        assertAll(
                () -> assertThat(conflicts(rule("maxLength", RuleSource.DATABASE_SCHEMA, "5"),
                        rule("maxLength", RuleSource.API_DOCUMENT, "5"))).isEmpty(),
                () -> assertThat(conflicts(rule("maxLength", RuleSource.MESSAGE, "3"),
                        rule("maxLength", RuleSource.API_DOCUMENT, "5"))).isEmpty(),
                () -> assertThat(conflicts(rule("required", RuleSource.BYTECODE).toBuilder()
                        .when(new Condition("loan.kind", List.of("FIXED"))).build(),
                        rule("maxLength", RuleSource.API_DOCUMENT, "5"))).isEmpty());
    }
}
