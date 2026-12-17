package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.flow.ControlFlow;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Reach;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class ReachTest {

    private static List<Integer> branchesBefore(final String name) throws IOException, AnalyzerException {
        final MethodNode method = FixtureMethods.method("TermValidator", name);
        final int at = new ErrorSites(Collections.emptySet()).in(method).get(0);
        return new Reach(ControlFlow.of(FixtureMethods.FIXTURE + "TermValidator", method)).of(at).stream()
                .map(each -> method.instructions.get(each.getBranch()).getOpcode()).distinct()
                .collect(Collectors.toList());
    }

    @Test
    @DisplayName("A throw after a range check depends on both of the range's comparisons")
    void readsBothBoundsOfARange() throws IOException, AnalyzerException {
        assertThat(branchesBefore("validate")).containsExactlyInAnyOrder(Opcodes.IF_ICMPLT, Opcodes.IF_ICMPLE);
    }

    @Test
    @DisplayName("A throw inside another check depends on its own check, then on the one around it")
    void readsTheChecksAroundANestedThrow() throws IOException, AnalyzerException {
        assertThat(branchesBefore("named")).containsExactly(Opcodes.IFNONNULL, Opcodes.IFLE);
    }
}
