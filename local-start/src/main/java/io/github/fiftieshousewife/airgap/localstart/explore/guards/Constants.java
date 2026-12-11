package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The numbers and text a check's code holds: in the methods it runs, and in the static initialiser of each other
// class it calls, where an enum's constants get their values. These are the values a field it reads is tried with.
final class Constants {

    private final Set<Object> values = new LinkedHashSet<>();

    void add(final MethodNode method) {
        for (final AbstractInsnNode each : method.instructions) {
            constant(each);
        }
    }

    void addInitial(final ClassNode other) {
        other.methods.stream().filter(method -> "<clinit>".equals(method.name)).forEach(this::add);
    }

    List<Object> found() {
        return new ArrayList<>(values);
    }

    private void constant(final AbstractInsnNode each) {
        final int opcode = each.getOpcode();
        if (opcode == Opcodes.BIPUSH || opcode == Opcodes.SIPUSH) {
            values.add(((IntInsnNode) each).operand);
        } else if (isSmallInt(opcode)) {
            values.add(opcode - Opcodes.ICONST_0);
        } else if (each instanceof LdcInsnNode) {
            loaded(((LdcInsnNode) each).cst);
        }
    }

    private void loaded(final Object constant) {
        if (isValue(constant)) {
            values.add(constant);
        }
    }

    private static boolean isSmallInt(final int opcode) {
        return opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.ICONST_5;
    }

    private static boolean isValue(final Object constant) {
        return constant instanceof Number || constant instanceof String;
    }
}
