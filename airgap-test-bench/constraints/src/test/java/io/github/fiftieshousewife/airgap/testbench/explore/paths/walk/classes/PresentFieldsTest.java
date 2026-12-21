package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class PresentFieldsTest {

    private static PresentFields straightLine() throws AnalyzerException {
        final MethodNode m = new MethodNode(Opcodes.ACC_STATIC, "run", "()V", null, null);
        for (int k = 0; k < 4; k++) {
            m.instructions.add(new InsnNode(Opcodes.NOP));
        }
        m.instructions.add(new InsnNode(Opcodes.RETURN));
        m.maxStack = 1;
        final Flow flow = new Flow(m);
        flow.analyse("Owner", true);
        return new PresentFields(flow, m, (ignoredFrom, ignoredTo) -> null);
    }

    @Test
    @DisplayName("A member is present only after the instruction that fails without it, each member by its own")
    void answersEachMemberFromItsOwnInstruction() throws AnalyzerException {
        final PresentFields present = straightLine();
        present.presentAfter(1, "a");
        present.presentAfter(3, "b");
        assertAll(
                () -> assertThat(present.isPresent("a", 0)).isFalse(),
                () -> assertThat(present.isPresent("a", 2)).isTrue(),
                () -> assertThat(present.isPresent("b", 2)).isFalse(),
                () -> assertThat(present.isPresent("b", 4)).isTrue());
    }
}
