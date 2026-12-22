package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The loops of one method, from its control flow. An edge is judged by where it lands once each goto on the way is
 * followed: a compiler writes a loop's {@code continue} as a jump forward to a goto back to the loop's head, and that
 * jump goes back as surely as the goto does.
 */
public final class Loops {

    private final Flow flow;

    public Loops(final Flow flow) {
        this.flow = flow;
    }

    /** @return the instruction an edge to the one given lands on, past each goto, label, line number and frame */
    public int landing(final int at) {
        final Set<Integer> passed = new HashSet<>();
        int i = at;
        while (i < instructions().size() && passed.add(i)) {
            final int next = past(i);
            if (next == i) {
                return i;
            }
            i = next;
        }
        return i;
    }

    /**
     * @return whether a loop runs the instruction more than once and the one before it once at most: a jump at or
     *     after the instruction lands back after the earlier one and at or before the instruction
     */
    public boolean isInLoopAfter(final int earlier, final int x) {
        return IntStream.range(x, instructions().size())
                .anyMatch(b -> flow.successors(b)
                        .stream()
                        .map(this::landing)
                        .anyMatch(head -> earlier < head && head <= x));
    }

    /** @return whether the branch lands back on a head at or before the instruction, so it is in the branch's loop */
    public boolean isBackEdgeOf(final int b, final int x) {
        return flow.successors(b)
                .stream()
                .anyMatch(s -> landing(s) <= Math.min(x, b) && flow.postDominates(x, s));
    }

    // Where the instruction passes on to with nothing done: a goto's target, the next after a label, line number or
    // frame; itself for any other
    private int past(final int i) {
        final AbstractInsnNode n = instructions().get(i);
        if (n.getOpcode() == Opcodes.GOTO) {
            return instructions().indexOf(((JumpInsnNode) n).label);
        }
        return n.getOpcode() < 0 ? i + 1 : i;
    }

    MethodNode method() {
        return flow.method();
    }

    Flow controlFlow() {
        return flow;
    }

    InsnList instructions() {
        return flow.method().instructions;
    }
}
