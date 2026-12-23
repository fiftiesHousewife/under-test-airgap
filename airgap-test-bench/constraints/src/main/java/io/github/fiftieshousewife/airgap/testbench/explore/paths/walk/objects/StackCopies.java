package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Copies on the stack, which build nothing: a value's copy, as a {@code dup} makes for each element of an array filled
 * one by one, and a cast, which leaves the value as it was.
 */
public final class StackCopies {

    private StackCopies() {
    }

    /** @return whether the instruction pushes a copy of the value below it */
    public static boolean isCopy(final AbstractInsnNode in) {
        return in.getOpcode() == Opcodes.DUP || in.getOpcode() == Opcodes.CHECKCAST;
    }

    /** @return the value copied, through any number of copies, or the value itself where it is no copy */
    public static SourceValue original(final Flow flow, final SourceValue v) {
        SourceValue s = v;
        while (s.insns.size() == 1 && isCopy(s.insns.iterator().next())) {
            final Frame<SourceValue> f = flow.frame(flow.method().instructions.indexOf(s.insns.iterator().next()));
            s = f.getStack(f.getStackSize() - 1);
        }
        return s;
    }
}
