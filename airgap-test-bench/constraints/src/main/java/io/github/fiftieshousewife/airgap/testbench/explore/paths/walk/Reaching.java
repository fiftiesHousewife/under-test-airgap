package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SwitchCases;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

// The ways to reach an instruction, each the branches taken on the way: a branch counts when the instruction
// post-dominates one of its successors and not the branch itself. A loop's back edge counts twice: its test on the
// later passes, and on the first pass the ways the loop's head is reached from outside it
final class Reaching {

    private static final int MOST_WAYS = 16;
    private static final String[] COMPARISONS = {"==", "!=", "<", ">=", ">", "<="};
    private static final int[] NEGATION = {1, 0, 3, 2, 5, 4};

    private final MethodWalk w;
    private final Map<Integer, List<List<Condition>>> reachOf = new HashMap<>();
    private final Map<Integer, List<List<Condition>>> enteredOf = new HashMap<>();
    private final Set<Integer> reaching = new HashSet<>();

    Reaching(final MethodWalk w) {
        this.w = w;
    }

    List<List<Condition>> reach(final int x) {
        final List<List<Condition>> done = reachOf.get(x);
        if (done != null) {
            return done;
        }
        if (!reaching.add(x)) {
            return Collections.singletonList(Collections.emptyList());
        }
        final List<List<Condition>> out = ways(x);
        reaching.remove(x);
        reachOf.put(x, out);
        return out;
    }

    static String pick(final int k, final boolean taken) {
        return taken ? COMPARISONS[k] : COMPARISONS[NEGATION[k]];
    }

    private List<List<Condition>> ways(final int x) {
        return ways(x, true);
    }

    // The ways to a loop's head from outside it, leaving out the loop's own back edges
    private List<List<Condition>> entered(final int head) {
        return enteredOf.computeIfAbsent(head, h -> ways(h, false));
    }

    private List<List<Condition>> ways(final int x, final boolean withBackEdges) {
        final List<List<Condition>> out = new ArrayList<>();
        for (int b = 0; b < w.m.instructions.size() && out.size() < MOST_WAYS; b++) {
            if (counts(b, x, withBackEdges)) {
                through(b, x, out);
            }
        }
        if (out.isEmpty()) {
            out.add(Collections.emptyList());
        }
        return out;
    }

    private boolean counts(final int b, final int x, final boolean withBackEdges) {
        return decides(b, x) && (withBackEdges || !isBackEdgeOf(b, x));
    }

    private boolean decides(final int b, final int x) {
        return w.flow.successors(b).size() >= 2 && w.flow.isLive(b) && (b == x || !w.flow.postDominates(x, b));
    }

    private void through(final int b, final int x, final List<List<Condition>> out) {
        for (final int s : w.flow.successors(b)) {
            if (w.flow.postDominates(x, s)) {
                extend(cond(b, s), reach(b), out);
                firstPass(b, s, out);
            }
        }
    }

    private void firstPass(final int b, final int s, final List<List<Condition>> out) {
        if (s <= b) {
            entered(s).stream()
                    .filter(conj -> !out.contains(conj))
                    .forEach(conj -> extend(null, Collections.singletonList(conj), out));
        }
    }

    // Whether the branch jumps back to a head at or before the instruction, so the instruction is in its loop
    private boolean isBackEdgeOf(final int b, final int x) {
        return w.flow.successors(b).stream().anyMatch(s -> s <= x && s <= b && w.flow.postDominates(x, s));
    }

    private static void extend(final Condition c, final List<List<Condition>> before, final List<List<Condition>> out) {
        for (final List<Condition> conj : before) {
            if (out.size() >= MOST_WAYS) {
                return;
            }
            final List<Condition> more = new ArrayList<>(conj);
            if (c != null) {
                more.add(c);
            }
            out.add(more);
        }
    }

    private Condition cond(final int b, final int s) {
        final AbstractInsnNode in = w.m.instructions.get(b);
        if (in instanceof JumpInsnNode) {
            return jump(b, s, (JumpInsnNode) in);
        }
        if (in instanceof TableSwitchInsnNode || in instanceof LookupSwitchInsnNode) {
            return new Condition(SwitchCases.operator(in, s, w.m.instructions), w.values.top(b, 0), null);
        }
        return null;
    }

    private Condition jump(final int b, final int s, final JumpInsnNode in) {
        final boolean taken = w.m.instructions.indexOf(in.label) == s;
        final int op = in.getOpcode();
        if (OpcodeNames.between(op, Opcodes.IFEQ, Opcodes.IFLE)) {
            return new Condition(pick(op - Opcodes.IFEQ, taken), w.values.top(b, 0), new Const(0));
        }
        if (OpcodeNames.between(op, Opcodes.IF_ICMPEQ, Opcodes.IF_ACMPNE)) {
            final String compared = pick((op - Opcodes.IF_ICMPEQ) % COMPARISONS.length, taken);
            return new Condition(compared, w.values.top(b, 1), w.values.top(b, 0));
        }
        if (OpcodeNames.between(op, Opcodes.IFNULL, Opcodes.IFNONNULL)) {
            return new Condition(pick(op - Opcodes.IFNULL, taken), w.values.top(b, 0), new Const(null));
        }
        return null;
    }
}
