package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

@DisplayName("A check failing where two fields of the body differ makes the first equal the second")
class EqualFieldsTest {

    @Test
    @DisplayName("One field's equals with another, found false, fails")
    void readsAnEqualsBetweenTwoFields() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "repeated"))
                .containsExactly("repeatPassword sameAs [password]");
    }

    @Test
    @DisplayName("Objects.equals of two fields, found false, fails")
    void readsObjectsEqualsBetweenTwoFields() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "matched"))
                .containsExactly("confirmedEmail sameAs [email]");
    }

    @Test
    @DisplayName("Two numbers read from the body, found different, fail")
    void readsTwoNumbersThatMustBeEqual() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "sameCount"))
                .containsExactly("installments sameAs [repayments]");
    }

    @Test
    @DisplayName("A field found unequal to a constant makes no rule between fields")
    void readsNoOtherFieldFromAConstant() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "constant")).noneMatch(rule -> rule.contains("sameAs"));
    }

    @Test
    @DisplayName("A check that fails where two fields are equal makes no rule that they be equal")
    void readsNoEqualityFromAFieldThatMustDiffer() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "different")).noneMatch(rule -> rule.contains("sameAs"));
    }

    @Test
    @DisplayName("An equalsIgnoreCase of two fields, found false, fails")
    void readsAnEqualsIgnoringCase() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "anyCase"))
                .containsExactly("confirmedCode sameAs [code]");
    }

    @Test
    @DisplayName("An equality checked only while another field is sent holds only then")
    void readsTheConditionAnEqualityHoldsUnder() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("RepeatedValidator", "grouped"))
                .containsExactly("groupName sameAs [name] when groupId sent");
    }
}
