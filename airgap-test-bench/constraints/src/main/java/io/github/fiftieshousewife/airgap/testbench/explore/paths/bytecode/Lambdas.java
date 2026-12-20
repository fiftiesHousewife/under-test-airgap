package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import java.util.List;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;

/** The lambdas and method references a method makes, through the JDK's lambda factory. */
public final class Lambdas {

    private static final String FACTORY = "java/lang/invoke/LambdaMetafactory";

    private Lambdas() {
    }

    /**
     * @param dynamic an invokedynamic instruction
     * @return whether it makes a lambda or a method reference
     */
    public static boolean isLambda(final InvokeDynamicInsnNode dynamic) {
        return FACTORY.equals(dynamic.bsm.getOwner()) && dynamic.bsmArgs.length > 1
                && dynamic.bsmArgs[1] instanceof Handle;
    }

    static Expression of(final InvokeDynamicInsnNode dynamic, final List<Expression> captured) {
        final Handle body = (Handle) dynamic.bsmArgs[1];
        return Lambda.builder()
                .owner(body.getOwner())
                .name(body.getName())
                .descriptor(body.getDesc())
                .bodyStatic(body.getTag() == Opcodes.H_INVOKESTATIC)
                .captured(captured)
                .build();
    }
}
