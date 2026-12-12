package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

class ConstantsTest {

    private static MethodNode method(final String name) {
        return new MethodNode(Opcodes.ACC_PUBLIC, name, "()V", null, null);
    }

    @Test
    void readsEachKindOfNumberAndTextAMethodHolds() {
        final MethodNode method = method("check");
        method.instructions.add(new InsnNode(Opcodes.ICONST_M1));
        method.instructions.add(new InsnNode(Opcodes.ICONST_5));
        method.instructions.add(new IntInsnNode(Opcodes.BIPUSH, 100));
        method.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 300));
        method.instructions.add(new LdcInsnNode(70_000));
        method.instructions.add(new LdcInsnNode(9L));
        method.instructions.add(new LdcInsnNode("ACTIVE"));
        final Constants constants = new Constants();
        constants.add(method);

        assertThat(constants.found()).containsExactly(-1, 5, 100, 300, 70_000, 9L, "ACTIVE");
    }

    @Test
    void leavesOutAConstantThatIsNeitherNumberNorText() {
        final MethodNode method = method("check");
        method.instructions.add(new LdcInsnNode(Type.getType("Ljava/lang/String;")));
        method.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
        final Constants constants = new Constants();
        constants.add(method);

        assertThat(constants.found()).isEmpty();
    }

    @Test
    void keepsEachValueOnceInTheOrderFirstRead() {
        final MethodNode method = method("check");
        method.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 300));
        method.instructions.add(new IntInsnNode(Opcodes.BIPUSH, 1));
        method.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 300));
        final Constants constants = new Constants();
        constants.add(method);

        assertThat(constants.found()).containsExactly(300, 1);
    }

    @Test
    void readsOnlyTheStaticInitialiserOfAnotherClass() {
        final ClassNode other = new ClassNode();
        final MethodNode initial = method("<clinit>");
        initial.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 300));
        final MethodNode elsewhere = method("isActive");
        elsewhere.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 999));
        other.methods.add(elsewhere);
        other.methods.add(initial);
        final Constants constants = new Constants();
        constants.addInitial(other);

        assertThat(constants.found()).containsExactly(300);
    }
}
