package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContradictionsTest {

    @Test
    @DisplayName("Opposite checks of a value contradict, but not of values that are not known, which may differ")
    void unknownValuesNeverContradict() {
        assertAll(
                () -> assertThat(Contradictions.contradicts(Arrays.asList(
                        new Condition("==", new Param(1), new Const(5)),
                        new Condition("!=", new Param(1), new Const(5))))).isTrue(),
                () -> assertThat(Contradictions.contradicts(Arrays.asList(
                        new Condition("==", new Unknown("big"), new Const(5)),
                        new Condition("!=", new Unknown("big"), new Const(5))))).isFalse());
    }

    @Test
    @DisplayName("A switch's condition is negated to the cases it leaves")
    void negatesASwitchToTheCasesItLeaves() {
        assertThat(Contradictions.negated(new Condition("switch in 2,3", new Param(1), null)).getOperator())
                .isEqualTo("switch not in 2,3");
    }
}
