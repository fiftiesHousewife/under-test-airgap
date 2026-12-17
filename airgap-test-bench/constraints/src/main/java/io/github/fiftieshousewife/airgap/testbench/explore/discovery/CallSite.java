package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.Optional;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// One place a method is run from, and the values on the stack it is given there: a call, whose object called on is
// below its arguments; or a lambda made of a method, whose captured values are its first parameters, the object it is
// run on first among them for a method of an object. A lambda's other parameters are given where it is run, so they
// are checked
final class CallSite {

    private static final String LAMBDAS = "java/lang/invoke/LambdaMetafactory";
    private final AbstractInsnNode at;
    private final int given;
    private final boolean onObject;

    private CallSite(final AbstractInsnNode at, final int given, final boolean onObject) {
        this.at = at;
        this.given = given;
        this.onObject = onObject;
    }

    static Optional<CallSite> of(final AbstractInsnNode at) {
        if (at instanceof MethodInsnNode) {
            final boolean onObject = at.getOpcode() != Opcodes.INVOKESTATIC;
            final int arguments = Type.getArgumentTypes(((MethodInsnNode) at).desc).length;
            return Optional.of(new CallSite(at, arguments + (onObject ? 1 : 0), onObject));
        }
        return lambdaTarget(at).map(target -> new CallSite(at,
                Type.getArgumentTypes(((InvokeDynamicInsnNode) at).desc).length, isOnObject(target)));
    }

    static Optional<Handle> lambdaTarget(final AbstractInsnNode at) {
        if (!(at instanceof InvokeDynamicInsnNode)) {
            return Optional.empty();
        }
        final InvokeDynamicInsnNode made = (InvokeDynamicInsnNode) at;
        return LAMBDAS.equals(made.bsm.getOwner()) && made.bsmArgs.length > 1 && made.bsmArgs[1] instanceof Handle
                ? Optional.of((Handle) made.bsmArgs[1]) : Optional.empty();
    }

    Optional<Origin> argument(final Origins origins, final int place) {
        final int index = place + (onObject ? 1 : 0);
        return index < given ? Optional.of(origins.onStack(at, given - 1 - index)) : Optional.empty();
    }

    Optional<AbstractInsnNode> objectCalledOn(final Origins origins) {
        return onObject && given > 0 ? origins.source(at, given - 1) : Optional.empty();
    }

    private static boolean isOnObject(final Handle target) {
        return target.getTag() != Opcodes.H_INVOKESTATIC && target.getTag() != Opcodes.H_NEWINVOKESPECIAL;
    }
}
