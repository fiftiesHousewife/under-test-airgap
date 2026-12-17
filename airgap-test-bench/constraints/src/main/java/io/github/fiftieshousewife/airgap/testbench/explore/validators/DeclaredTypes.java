package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.Optional;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The Java type an instruction declares for the value it gives, as a descriptor: a call's return type, a field's
// type. The stack itself holds no such type, as the JVM keeps a boolean, a char and an int alike
final class DeclaredTypes {

    private DeclaredTypes() {
    }

    static Optional<String> of(final AbstractInsnNode made) {
        if (made instanceof MethodInsnNode) {
            return Optional.of(Type.getReturnType(((MethodInsnNode) made).desc).getDescriptor());
        }
        return made instanceof FieldInsnNode ? Optional.of(((FieldInsnNode) made).desc) : Optional.empty();
    }
}
