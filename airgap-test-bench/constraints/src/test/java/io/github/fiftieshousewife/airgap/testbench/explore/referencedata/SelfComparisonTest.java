package io.github.fiftieshousewife.airgap.testbench.explore.referencedata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

class SelfComparisonTest {

    private static final String TYPE = "example/Kind";

    @Test
    @DisplayName("A test of 0 or 1 against zero jumps as it says; a test of anything else, or another test, is unknown")
    void runsAZeroTestOnABitOnly() {
        assertAll(
                () -> assertThat(run(new InsnNode(Opcodes.ICONST_1), Opcodes.IFEQ)).contains(true),
                () -> assertThat(run(new InsnNode(Opcodes.ICONST_0), Opcodes.IFEQ)).contains(false),
                () -> assertThat(run(new InsnNode(Opcodes.ICONST_0), Opcodes.IFNE)).contains(true),
                () -> assertThat(run(new VarInsnNode(Opcodes.ALOAD, 0), Opcodes.IFEQ)).isEmpty(),
                () -> assertThat(run(new InsnNode(Opcodes.ICONST_1), Opcodes.IFLT)).isEmpty());
    }

    private static Optional<Boolean> run(final AbstractInsnNode pushed, final int jump) {
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "isFirst", "()Z", null, null);
        final LabelNode zero = new LabelNode();
        method.instructions.add(pushed);
        method.instructions.add(new JumpInsnNode(jump, zero));
        method.instructions.add(new InsnNode(Opcodes.ICONST_1));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        method.instructions.add(zero);
        method.instructions.add(new InsnNode(Opcodes.ICONST_0));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        return new SelfComparison(TYPE, method, List.of("FIRST")).resultFor("FIRST");
    }
}
