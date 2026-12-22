package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;

/**
 * The ways out of a method's loops other than the test at each loop's head: a throw, a return, or a jump out such as
 * a {@code break}. A place in a loop is reached on a later pass only where each pass before it stayed in the loop,
 * which a way out reached before the place can stop.
 */
public final class LoopExits {

    private final Loops loops;

    public LoopExits(final Loops loops) {
        this.loops = loops;
    }

    /** @return whether a pass of the innermost loop round the instruction may leave the loop before reaching it */
    public boolean mayLeaveBefore(final int x) {
        return innermost(x).filter(loop -> loop.head != x)
                .map(loop -> leavesBefore(loop, x))
                .orElse(false);
    }

    private boolean leavesBefore(final Region loop, final int x) {
        final Deque<Integer> next = new ArrayDeque<>(Collections.singletonList(loop.head));
        final Set<Integer> seen = new HashSet<>(next);
        seen.add(x);
        while (!next.isEmpty()) {
            final int i = next.pop();
            if (leaves(i, loop)) {
                return true;
            }
            successors(i).stream()
                    .filter(t -> loop.holds(t) && seen.add(t))
                    .forEach(next::push);
        }
        return false;
    }

    // The innermost loop round the instruction: the latest head at or before it a branch at or after it lands back on
    private Optional<Region> innermost(final int x) {
        Region loop = null;
        for (int b = x; b < loops.instructions().size(); b++) {
            final int head = backTo(b, x);
            if (head >= 0 && (loop == null || head >= loop.head)) {
                loop = new Region(head, b);
            }
        }
        return Optional.ofNullable(loop);
    }

    private int backTo(final int b, final int x) {
        return successors(b).stream()
                .mapToInt(loops::landing)
                .filter(head -> head <= x)
                .max()
                .orElse(-1);
    }

    private boolean leaves(final int i, final Region loop) {
        final int op = loops.instructions().get(i).getOpcode();
        if (op == Opcodes.ATHROW || OpcodeNames.between(op, Opcodes.IRETURN, Opcodes.RETURN)) {
            return true;
        }
        return i != test(loop.head) && successors(i).stream().anyMatch(s -> !loop.holds(loops.landing(s)));
    }

    // The loop's own test: the first branch from its head
    private int test(final int head) {
        return IntStream.range(head, loops.instructions().size())
                .filter(i -> successors(i).size() >= 2)
                .findFirst()
                .orElse(-1);
    }

    private Set<Integer> successors(final int i) {
        return loops.controlFlow().successors(i);
    }

    // A loop's instructions, from its head to its last back edge
    private static final class Region {

        final int head;
        final int end;

        Region(final int head, final int end) {
            this.head = head;
            this.end = end;
        }

        boolean holds(final int i) {
            return i >= head && i <= end;
        }
    }
}
