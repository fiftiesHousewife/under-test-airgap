package io.github.fiftieshousewife.airgap.testbench.explore.referencedata;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

// An enum method run for one of its constants, as far as it only loads itself and its constants, compares them, and
// returns 0 or 1: what it returns, or none where it does anything else
final class SelfComparison {

    private static final int MOST_STEPS = 200;
    private static final Object UNKNOWN = new Object();
    private final String type;
    private final MethodNode method;
    private final List<String> constants;
    private final Deque<Object> stack = new ArrayDeque<>();
    private String self;

    SelfComparison(final String type, final MethodNode method, final List<String> constants) {
        this.type = type;
        this.method = method;
        this.constants = constants;
    }

    Optional<Boolean> resultFor(final String constant) {
        self = constant;
        stack.clear();
        AbstractInsnNode at = method.instructions.getFirst();
        for (int step = 0; step < MOST_STEPS && at != null; step++) {
            if (at.getOpcode() == Opcodes.IRETURN) {
                return returned();
            }
            final Optional<AbstractInsnNode> next = run(at);
            if (!next.isPresent()) {
                return Optional.empty();
            }
            at = next.get();
        }
        return Optional.empty();
    }

    private Optional<Boolean> returned() {
        final Object value = popped();
        return value instanceof Integer ? Optional.of((Integer) value != 0) : Optional.empty();
    }

    private Optional<AbstractInsnNode> run(final AbstractInsnNode at) {
        if (at.getOpcode() < 0) {
            return Optional.of(at.getNext());
        }
        if (at instanceof JumpInsnNode) {
            return taken(at.getOpcode()).map(jumps -> jumps ? ((JumpInsnNode) at).label : at.getNext());
        }
        final Optional<Object> pushed = pushed(at);
        pushed.ifPresent(stack::push);
        return pushed.map(ignored -> at.getNext());
    }

    private Optional<Object> pushed(final AbstractInsnNode at) {
        if (at instanceof VarInsnNode) {
            return isSelf((VarInsnNode) at) ? Optional.of(self) : Optional.empty();
        }
        if (at instanceof FieldInsnNode) {
            return isConstant((FieldInsnNode) at) ? Optional.of(((FieldInsnNode) at).name) : Optional.empty();
        }
        return bit(at.getOpcode() - Opcodes.ICONST_0);
    }

    private static boolean isSelf(final VarInsnNode load) {
        return load.getOpcode() == Opcodes.ALOAD && load.var == 0;
    }

    private boolean isConstant(final FieldInsnNode field) {
        return field.getOpcode() == Opcodes.GETSTATIC && constants.contains(field.name)
                && ("L" + type + ";").equals(field.desc);
    }

    private static Optional<Object> bit(final int bit) {
        return bit == 0 || bit == 1 ? Optional.of(bit) : Optional.empty();
    }

    private Optional<Boolean> taken(final int opcode) {
        if (opcode == Opcodes.GOTO) {
            return Optional.of(true);
        }
        if (opcode == Opcodes.IF_ACMPEQ || opcode == Opcodes.IF_ACMPNE) {
            return compared(opcode == Opcodes.IF_ACMPEQ);
        }
        return zeroTest(opcode);
    }

    private Optional<Boolean> compared(final boolean jumpsWhenSame) {
        final Object right = popped();
        final Object left = popped();
        return left instanceof String && right instanceof String
                ? Optional.of(left.equals(right) == jumpsWhenSame) : Optional.empty();
    }

    private Optional<Boolean> zeroTest(final int opcode) {
        if (opcode != Opcodes.IFEQ && opcode != Opcodes.IFNE) {
            return Optional.empty();
        }
        final Object value = popped();
        return value instanceof Integer ? Optional.of(((Integer) value == 0) == (opcode == Opcodes.IFEQ))
                : Optional.empty();
    }

    private Object popped() {
        return stack.isEmpty() ? UNKNOWN : stack.pop();
    }
}
