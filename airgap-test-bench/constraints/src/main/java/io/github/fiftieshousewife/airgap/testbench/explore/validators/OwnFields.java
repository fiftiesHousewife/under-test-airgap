package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

// A value read from a field of the object a method is called on, as a builder's check reads the value an earlier call
// set; any other value no rule of Origins reads is checked
final class OwnFields {

    private OwnFields() {
    }

    static Origin of(final Origins origins, final AbstractInsnNode made, final MethodNode method) {
        final boolean own = made.getOpcode() == Opcodes.GETFIELD && (method.access & Opcodes.ACC_STATIC) == 0
                && origins.source(made, 0).filter(OwnFields::isThis).isPresent();
        return own ? Origin.builder().field(((FieldInsnNode) made).name).build() : Origin.checked();
    }

    private static boolean isThis(final AbstractInsnNode loaded) {
        return loaded.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) loaded).var == 0;
    }
}
