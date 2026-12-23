package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RouteConditionsTest {

    @Test
    @DisplayName("A loop's test is a call of hasNext with no arguments, whatever its receiver")
    void findsALoopsTestByItsCall() {
        assertAll(
                () -> assertThat(RouteConditions.isLoop(test("hasNext", Collections.emptyList()))).isTrue(),
                () -> assertThat(RouteConditions.isLoop(test("hasNext",
                        Collections.singletonList(new Const(1))))).isFalse(),
                () -> assertThat(RouteConditions.isLoop(test("isEmpty", Collections.emptyList()))).isFalse());
    }

    private static Condition test(final String name, final List<Term> arguments) {
        return new Condition("==", CallTo.builder()
                .owner("java/util/Iterator")
                .name(name)
                .descriptor("()Z")
                .receiver(new Param(1))
                .arguments(arguments)
                .build(), new Const(1));
    }
}
