package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;

/** The method a lambda or method reference runs, read from the instruction that makes it. */
public final class Lambdas {

    private Lambdas() {
    }

    /** @return the method the lambda the instruction makes runs, or null where it makes none */
    public static Handle handleOf(final InvokeDynamicInsnNode indy) {
        final boolean lambda = "java/lang/invoke/LambdaMetafactory".equals(indy.bsm.getOwner())
                && indy.bsmArgs.length >= 2;
        return lambda && indy.bsmArgs[1] instanceof Handle ? (Handle) indy.bsmArgs[1] : null;
    }
}
