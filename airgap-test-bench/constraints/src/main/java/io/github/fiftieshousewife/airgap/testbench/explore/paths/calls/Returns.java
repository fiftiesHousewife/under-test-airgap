package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InsnList;

// The value a method returns: the one value its returns have, or one of them, each with the ways to its return
final class Returns {

    private Returns() {
    }

    static Expression of(final MethodConditions conditions) {
        final InsnList instructions = conditions.getMethod().instructions;
        final List<Expression> values = new ArrayList<>();
        final List<List<List<Condition>>> when = new ArrayList<>();
        for (int at = 0; at < instructions.size(); at++) {
            if (returnsValue(instructions.get(at).getOpcode())) {
                values.add(conditions.getExpressions().onStack(at, 0));
                when.add(conditions.of(at));
            }
        }
        return values.size() == 1 ? values.get(0) : merged(values, when);
    }

    private static boolean returnsValue(final int opcode) {
        return opcode >= Opcodes.IRETURN && opcode <= Opcodes.ARETURN;
    }

    private static Expression merged(final List<Expression> values, final List<List<List<Condition>>> when) {
        return values.isEmpty() ? new Unknown("no return") : new Merged(values, when);
    }
}
