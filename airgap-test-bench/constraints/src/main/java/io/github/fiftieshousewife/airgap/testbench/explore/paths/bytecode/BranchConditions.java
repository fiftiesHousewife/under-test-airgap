package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.flow.Dependence;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

// The condition that holds on one side of a branch: a jump's comparison, turned round on the side it doesn't jump to,
// or the cases of a switch that lead to that side
final class BranchConditions {

    private static final String[] COMPARISONS = {"==", "!=", "<", ">=", ">", "<="};
    private final MethodNode method;
    private final MethodExpressions expressions;

    BranchConditions(final MethodNode method, final MethodExpressions expressions) {
        this.method = method;
        this.expressions = expressions;
    }

    Optional<Condition> of(final Dependence way) {
        final AbstractInsnNode branch = method.instructions.get(way.getBranch());
        if (branch instanceof JumpInsnNode) {
            return jump((JumpInsnNode) branch, way);
        }
        if (branch instanceof TableSwitchInsnNode || branch instanceof LookupSwitchInsnNode) {
            return Optional.of(cases(SwitchCases.of(branch), way));
        }
        return Optional.empty();
    }

    private Optional<Condition> jump(final JumpInsnNode jump, final Dependence way) {
        final int opcode = jump.getOpcode();
        final int kind = Jumps.kind(opcode);
        if (kind < 0) {
            return Optional.empty();
        }
        final boolean taken = method.instructions.indexOf(jump.label) == way.getSide();
        final int at = way.getBranch();
        final boolean two = Jumps.comparesTwo(opcode);
        final Expression left = expressions.onStack(at, two ? 1 : 0);
        final Expression right = two ? expressions.onStack(at, 0) : Jumps.comparedWith(opcode);
        return Optional.of(Jumps.compared(operator(kind, taken), left, right));
    }

    // The comparisons come in pairs that are each other's opposite, so the other of a pair is the index with its
    // lowest bit turned over
    private static String operator(final int kind, final boolean taken) {
        return COMPARISONS[taken ? kind : kind ^ 1];
    }

    private Condition cases(final SwitchCases cases, final Dependence way) {
        final List<Integer> leading = cases.leadingTo(method.instructions.get(way.getSide()));
        final Expression switched = expressions.onStack(way.getBranch(), 0);
        return leading.isEmpty() ? new Condition("not in", switched, new Constant(cases.all()))
                : new Condition("in", switched, new Constant(leading));
    }
}
