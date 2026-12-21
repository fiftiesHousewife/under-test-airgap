package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/**
 * The body's members a method has checked are present before an instruction, on every way to it: a branch that goes on
 * only where a member is present, such as {@code body.has("x")} or {@code body.get("x") != null}, which every way from
 * the method's start to the instruction passes through. Found by leaving out that branch's edge: the instructions then
 * out of reach are those only it leads to. Each catch block's start counts as a start too, as exceptions' edges aren't
 * recorded, so a use in one is never taken as checked by a branch outside it. A member is present after an instruction
 * that fails without it, too: a use of it, or a call whose callee fails where it is absent.
 */
public final class PresentFields {

    private static final int ALL = -1;

    private final Flow flow;
    private final MethodNode m;
    private final BiFunction<Integer, Integer, Condition> conditionOf;
    private final Map<Long, BitSet> reachedWithoutEdge = new HashMap<>();
    private List<Check> found;

    /**
     * @param flow the method's flow, analysed with its edges before the first question
     * @param conditionOf the condition that holds on the edge from one instruction to another, or null for none
     */
    public PresentFields(final Flow flow, final MethodNode m,
            final BiFunction<Integer, Integer, Condition> conditionOf) {
        this.flow = flow;
        this.m = m;
        this.conditionOf = conditionOf;
    }

    /** Notes that the member is present after the instruction, as it fails where the member is absent. */
    public void presentAfter(final int at, final String path) {
        checks().add(new Check(at, ALL, path));
    }

    /** @return whether every way to the instruction passed a check that the body's member at the path is present */
    public boolean isPresent(final String path, final int at) {
        return checks().stream()
                .filter(check -> check.path.equals(path))
                .anyMatch(check -> !reachedWithout(check.from, check.to).get(at));
    }

    private List<Check> checks() {
        if (found == null) {
            found = new ArrayList<>();
            for (int b = 0; b < m.instructions.size(); b++) {
                checksAt(b);
            }
        }
        return found;
    }

    private void checksAt(final int b) {
        if (flow.successors(b).size() < 2) {
            return;
        }
        for (final int s : flow.successors(b)) {
            final String path = BodyPresence.presentBy(conditionOf.apply(b, s));
            if (path != null) {
                found.add(new Check(b, s, path));
            }
        }
    }

    private BitSet reachedWithout(final int from, final int to) {
        return reachedWithoutEdge.computeIfAbsent(((long) from << Integer.SIZE) | (to & 0xFFFF_FFFFL),
                ignored -> reached(from, to));
    }

    private BitSet reached(final int from, final int to) {
        final BitSet seen = new BitSet();
        final Deque<Integer> next = new ArrayDeque<>(starts());
        while (!next.isEmpty()) {
            final int i = next.pop();
            if (!seen.get(i)) {
                seen.set(i);
                flow.successors(i)
                        .stream()
                        .filter(s -> i != from || to != ALL && s != to)
                        .forEach(next::push);
            }
        }
        return seen;
    }

    private List<Integer> starts() {
        final List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (final TryCatchBlockNode t : m.tryCatchBlocks) {
            starts.add(m.instructions.indexOf(t.handler));
        }
        return starts;
    }

    // An edge that goes on only where the body's member at the path is present, or every edge out of an instruction
    private static final class Check {

        private final int from;
        private final int to;
        private final String path;

        Check(final int from, final int to, final String path) {
            this.from = from;
            this.to = to;
            this.path = path;
        }
    }
}
