package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import java.util.Collection;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class GateNumbersTest {

    private static Collection<Integer> numbersIn(final String method) {
        return new TreeMap<>(GateNumbers.of(WalkFixtures.walker()
                        .method(Type.getInternalName(Approvals.class), method, "(Ljava/lang/String;)V")))
                .values();
    }

    @Test
    @DisplayName("Each part of an && is a gate numbered in turn, and a jump on equals takes the call's number")
    void numbersEachGateAsTheAgentDoes() {
        assertAll(
                () -> assertThat(numbersIn("submit")).containsExactly(0, 1, 2),
                () -> assertThat(numbersIn("keep")).containsExactly(0));
    }
}
