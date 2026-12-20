package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;

// The constant an instruction pushes, if it pushes one
final class Constants {

    private Constants() {
    }

    static Optional<Expression> of(final AbstractInsnNode instruction) {
        final int opcode = instruction.getOpcode();
        if (opcode == Opcodes.ACONST_NULL) {
            return Optional.of(new Constant(null));
        }
        if (opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.DCONST_1) {
            return Optional.of(new Constant(small(opcode)));
        }
        return operand(instruction);
    }

    private static Optional<Expression> operand(final AbstractInsnNode instruction) {
        if (instruction instanceof IntInsnNode && instruction.getOpcode() != Opcodes.NEWARRAY) {
            return Optional.of(new Constant(((IntInsnNode) instruction).operand));
        }
        if (instruction instanceof LdcInsnNode) {
            return Optional.of(new Constant(((LdcInsnNode) instruction).cst));
        }
        return Optional.empty();
    }

    // ICONST_M1 to ICONST_5, LCONST_0 and 1, FCONST_0 to 2, DCONST_0 and 1, in that order
    private static Object small(final int opcode) {
        if (opcode <= Opcodes.ICONST_5) {
            return opcode - Opcodes.ICONST_0;
        }
        if (opcode <= Opcodes.LCONST_1) {
            return (long) (opcode - Opcodes.LCONST_0);
        }
        return opcode <= Opcodes.FCONST_2 ? (float) (opcode - Opcodes.FCONST_0) : (double) (opcode - Opcodes.DCONST_0);
    }
}
