package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Opcodes;

// What each conditional jump compares: its kind's place among the comparisons, whether it compares two values on the
// stack or one with zero or null, and that constant
final class Jumps {

    private static final Map<Integer, Integer> KINDS = kindsByOpcode();

    private Jumps() {
    }

    static int kind(final int opcode) {
        return KINDS.getOrDefault(opcode, -1);
    }

    private static Map<Integer, Integer> kindsByOpcode() {
        final Map<Integer, Integer> kinds = new HashMap<>();
        for (int each = Opcodes.IFEQ; each <= Opcodes.IFLE; each++) {
            kinds.put(each, each - Opcodes.IFEQ);
        }
        for (int each = Opcodes.IF_ICMPEQ; each <= Opcodes.IF_ICMPLE; each++) {
            kinds.put(each, each - Opcodes.IF_ICMPEQ);
        }
        kinds.put(Opcodes.IF_ACMPEQ, 0);
        kinds.put(Opcodes.IF_ACMPNE, 1);
        kinds.put(Opcodes.IFNULL, 0);
        kinds.put(Opcodes.IFNONNULL, 1);
        return kinds;
    }

    static boolean comparesTwo(final int opcode) {
        return opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ACMPNE;
    }

    // A comparison of longs, floats or doubles: a compare instruction, then a jump on its result against zero, read as
    // the comparison of the two values
    static Condition compared(final String operator, final Expression left, final Expression right) {
        final boolean againstZero = right instanceof Constant
                && Integer.valueOf(0).equals(((Constant) right).getHeld());
        if (againstZero && left instanceof Arithmetic && "compare".equals(((Arithmetic) left).getOperator())) {
            final Arithmetic compare = (Arithmetic) left;
            return new Condition(operator, compare.getLeft(), compare.getRight());
        }
        return new Condition(operator, left, right);
    }

    static Expression comparedWith(final int opcode) {
        return new Constant(opcode >= Opcodes.IFNULL ? null : 0);
    }
}
