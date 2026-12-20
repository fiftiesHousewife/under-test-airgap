package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// An object made in a method, as the call to the constructor that made it
final class Constructed {

    private final MethodWalk w;

    Constructed(final MethodWalk w) {
        this.w = w;
    }

    Term of(final Made made, final AbstractInsnNode created) {
        for (AbstractInsnNode x = created.getNext(); x != null; x = x.getNext()) {
            if (isConstructorOf(x, made) && isOn(x, created)) {
                final MethodInsnNode mi = (MethodInsnNode) x;
                return CallTo.builder()
                        .owner(mi.owner)
                        .name("<init>")
                        .descriptor(mi.desc)
                        .receiver(made)
                        .arguments(w.values.args(w.m.instructions.indexOf(x), mi.desc))
                        .build();
            }
        }
        return made;
    }

    static AbstractInsnNode previousReal(final AbstractInsnNode x) {
        AbstractInsnNode p = x.getPrevious();
        while (p != null && p.getOpcode() < 0) {
            p = p.getPrevious();
        }
        return p;
    }

    private static boolean isConstructorOf(final AbstractInsnNode x, final Made made) {
        return x instanceof MethodInsnNode && "<init>".equals(((MethodInsnNode) x).name)
                && ((MethodInsnNode) x).owner.equals(made.getType());
    }

    private boolean isOn(final AbstractInsnNode x, final AbstractInsnNode created) {
        final Frame<SourceValue> f = w.flow.frame(w.m.instructions.indexOf(x));
        if (f == null) {
            return false;
        }
        final int arguments = Type.getArgumentTypes(((MethodInsnNode) x).desc).length;
        final SourceValue recv = f.getStack(f.getStackSize() - 1 - arguments);
        return recv.insns.stream()
                .anyMatch(r -> r == created || r.getOpcode() == Opcodes.DUP && previousReal(r) == created);
    }
}
