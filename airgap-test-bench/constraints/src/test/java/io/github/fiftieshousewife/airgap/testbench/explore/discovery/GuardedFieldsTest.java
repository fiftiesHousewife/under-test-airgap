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

    @Test
    @DisplayName("A field needed only past a test of another field that can't be read is no required field")
    void readsNoRequiredFieldPastATestThatCantBeRead() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.heldEitherWay("enums/TypedValidator", "validate"))
                .containsExactly("productId required []");
    }

    @Test
    @DisplayName("A condition is kept where its other side reaches the same throw only through another condition")
    void keepsAConditionWhoseOtherSideSharesTheThrow() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("paths/SharedValidator", "shared"))
                .containsOnly("b required [] when type in [1]", "c required [] when type in [2]");
    }

    @Test
    @DisplayName("A condition inside a loop is kept, though the loop comes round to it again")
    void keepsAConditionInsideALoop() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.rulesOf("paths/SharedValidator", "looped"))
                .containsExactly("amount required [] when type in [1]");
    }

    @Test
    @DisplayName("A check under either of two conditions holds under each, not always")
    void keepsEachOfTwoConditions() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.heldEitherWay("paths/SharedValidator", "either"))
                .containsOnly("a required [] when type in [1]", "a required [] when other sent");
    }
}
