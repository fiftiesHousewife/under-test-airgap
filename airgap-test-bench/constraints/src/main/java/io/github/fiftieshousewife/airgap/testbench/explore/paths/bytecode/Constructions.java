package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.Optional;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Where a method calls the constructor of an object it made. */
public final class Constructions {

    private Constructions() {
    }

    /**
     * @param conditions the method's conditions, which hold its code and its values
     * @param made the value of one of its {@code new} instructions
     * @return the index of the constructor call on it, if the method makes the call
     */
    public static Optional<Integer> of(final MethodConditions conditions, final Expression made) {
        final MethodExpressions expressions = conditions.getExpressions();
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final int count = argumentCount(conditions.getMethod().instructions.get(at));
            if (count >= 0 && expressions.onStack(at, count).equals(made)) {
                return Optional.of(at);
            }
        }
        return Optional.empty();
    }

    /**
     * @param instruction any instruction, a constructor call or not
     * @return how many arguments it passes, if it calls a constructor; else -1
     */
    public static int argumentCount(final AbstractInsnNode instruction) {
        final boolean constructor = instruction instanceof MethodInsnNode
                && "<init>".equals(((MethodInsnNode) instruction).name);
        return constructor ? Type.getArgumentTypes(((MethodInsnNode) instruction).desc).length : -1;
    }
}
