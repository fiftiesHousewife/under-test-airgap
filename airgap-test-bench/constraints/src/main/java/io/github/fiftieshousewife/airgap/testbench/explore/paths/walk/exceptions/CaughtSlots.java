package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The parameter slots of a call in a catch block that receive the exception it caught, which the block's first
// instruction stores in a local
final class CaughtSlots {

    private final Flow flow;
    private final int local;

    CaughtSlots(final Flow flow, final AbstractInsnNode handler) {
        this.flow = flow;
        this.local = storedIn(handler);
    }

    Set<Integer> of(final MethodInsnNode call) {
        final Frame<SourceValue> frame = flow.frame(flow.method().instructions.indexOf(call));
        return local < 0 || frame == null ? new HashSet<>() : of(call, frame);
    }

    private Set<Integer> of(final MethodInsnNode call, final Frame<SourceValue> frame) {
        final int[] slots = CallTo.argumentSlots(call.desc, call.getOpcode() != Opcodes.INVOKESTATIC);
        final int first = frame.getStackSize() - slots.length;
        return IntStream.range(0, slots.length)
                .filter(k -> isCaught(frame.getStack(first + k)))
                .mapToObj(k -> slots[k])
                .collect(Collectors.toSet());
    }

    private boolean isCaught(final SourceValue v) {
        return !v.insns.isEmpty() && v.insns.stream()
                .allMatch(x -> x.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) x).var == local);
    }

    private static int storedIn(final AbstractInsnNode handler) {
        AbstractInsnNode x = handler;
        while (x != null && x.getOpcode() < 0) {
            x = x.getNext();
        }
        return x != null && x.getOpcode() == Opcodes.ASTORE ? ((VarInsnNode) x).var : -1;
    }
}
