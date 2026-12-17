package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class GuardedFieldsTest {

    @Test
    @DisplayName("A null check reached only while the field is sent makes it no required field; an unguarded one does")
    void readsNoRequiredFieldUnderAGuardOnItself() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.heldEitherWay("PairedValidator", "guarded"))
                .contains("name required []")
                .doesNotContain("groupId required []");
    }

    @Test
    @DisplayName("A test passed a field's name and another value is no rule on the field's own value")
    void readsNoRuleFromATestComputedFromAField() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("ChangedValidator", "validate")).containsExactly("name required []");
    }
}
