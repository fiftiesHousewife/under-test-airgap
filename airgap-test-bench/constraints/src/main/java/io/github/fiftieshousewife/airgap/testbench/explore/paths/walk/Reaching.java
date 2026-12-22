package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.LoopExits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Loops;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SwitchCases;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Ways;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

// The ways to reach an instruction, each the branches taken on the way: a branch counts when the instruction
// post-dominates one of its successors and not the branch itself. A loop's back edge counts twice: its test on the
// later passes, and on the first pass the ways the loop's head is reached from outside it. A way on a loop's item is
// undecided where an earlier item may have left the loop before reaching the instruction. Past the ways the limits
// list, one more stands for the rest (see Ways), and the limit reached is listed
final class Reaching {

    private static final String[] COMPARISONS = {"==", "!=", "<", ">=", ">", "<="};
    private static final int[] NEGATION = {1, 0, 3, 2, 5, 4};

    final Loops loops;
    private final LoopExits exits;
    private final MethodWalk w;
    private final Map<Integer, List<List<Condition>>> reachOf = new HashMap<>();
    private final Map<Integer, List<List<Condition>>> enteredOf = new HashMap<>();
    private final Set<Integer> reaching = new HashSet<>();

    Reaching(final MethodWalk w) {
        this.w = w;
        this.loops = new Loops(w.flow);
        this.exits = new LoopExits(loops);
    }

    List<List<Condition>> reach(final int x) {
        final List<List<Condition>> done = reachOf.get(x);
        if (done != null) {
            return done;
        }
        if (!reaching.add(x)) {
            return Collections.singletonList(Collections.emptyList());
        }
        final List<List<Condition>> out = exits.mayLeaveBefore(x) ? Each.mayHaveLeft(ways(x)) : ways(x);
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
        final Ways out = new Ways(w.g.limits.getWays());
        IntStream.range(0, w.m.instructions.size())
                .filter(b -> counts(b, x, withBackEdges))
                .forEach(b -> through(b, x, out));
        if (out.isCut()) {
            w.reached("ways", out.most(), String.format(Locale.ROOT,
                    "one way to instruction %d stands for the rest", x));
        }
        return out.listed();
    }

    private boolean counts(final int b, final int x, final boolean withBackEdges) {
        return decides(b, x) && (withBackEdges || !loops.isBackEdgeOf(b, x));
    }

    private boolean decides(final int b, final int x) {
        return w.flow.successors(b).size() >= 2 && w.flow.isLive(b) && (b == x || !w.flow.postDominates(x, b));
    }

    private void through(final int b, final int x, final Ways out) {
        for (final int s : w.flow.successors(b)) {
            if (w.flow.postDominates(x, s)) {
                extend(cond(b, s), reach(b), out);
                firstPass(b, s, out);
            }
        }
    }

    private void firstPass(final int b, final int s, final Ways out) {
        final int head = loops.landing(s);
        if (head <= b) {
            entered(head).stream()
                    .filter(conj -> !out.has(conj))
                    .forEach(conj -> extend(null, Collections.singletonList(conj), out));
        }
    }

    private static void extend(final Condition c, final List<List<Condition>> before, final Ways out) {
        for (final List<Condition> conj : before) {
            final List<Condition> more = new ArrayList<>(conj);
            if (c != null) {
                more.add(c);
            }
            out.add(more);
        }
    }

    Condition cond(final int b, final int s) {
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
