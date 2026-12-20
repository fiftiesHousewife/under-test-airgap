package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The term each value on the stack stands for, built from the instructions that set it; a value set in several places
// is a merge, with the conditions on each while they stay small
final class Values {

    private static final int MOST_GATING = 2;
    private static final int MOST_WAYS = 4;
    private static final int MOST_CONDITIONS = 8;
    private static final int DEEPEST = 30;

    private final MethodWalk w;
    private final Set<AbstractInsnNode> building = new HashSet<>();
    private int gating;

    Values(final MethodWalk w) {
        this.w = w;
    }

    Term top(final int i, final int down) {
        final Frame<SourceValue> f = w.flow.frame(i);
        return value(f.getStack(f.getStackSize() - 1 - down));
    }

    List<Term> args(final int i, final String desc) {
        final int n = Type.getArgumentTypes(desc).length;
        final List<Term> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            out.add(top(i, n - 1 - k));
        }
        return out;
    }

    Map<Integer, Term> actuals(final int i, final String desc, final boolean isStatic) {
        final Type[] ts = Type.getArgumentTypes(desc);
        final Map<Integer, Term> out = new HashMap<>();
        int slot = 0;
        if (!isStatic) {
            out.put(slot++, top(i, ts.length));
        }
        for (int k = 0; k < ts.length; k++) {
            out.put(slot, top(i, ts.length - 1 - k));
            slot += ts[k].getSize();
        }
        return out;
    }

    int line(final int i) {
        for (AbstractInsnNode x = w.m.instructions.get(i); x != null; x = x.getPrevious()) {
            if (x instanceof LineNumberNode) {
                return ((LineNumberNode) x).line;
            }
        }
        return -1;
    }

    Term value(final SourceValue v) {
        if (v.insns.isEmpty()) {
            return new Unknown("entry");
        }
        final List<AbstractInsnNode> defs = definitions(v);
        if (defs.size() == 1) {
            return insn(defs.get(0));
        }
        final Steps.Definitions merged = new Steps.Definitions();
        defs.forEach(x -> merged.add(insn(x), w.m.instructions.indexOf(x)));
        return merged.merged(this);
    }

    boolean isTooDeep() {
        return building.size() > DEEPEST;
    }

    Term gated(final List<Term> xs, final List<List<Integer>> at) {
        if (gating > MOST_GATING) {
            return new Merge(xs);
        }
        gating++;
        try {
            final List<List<List<Condition>>> when = new ArrayList<>();
            for (final List<Integer> defs : at) {
                final List<List<Condition>> dnf = conditionsAt(defs);
                if (isTooLarge(dnf)) {
                    return new Merge(xs);
                }
                when.add(dnf);
            }
            return new Merge(xs, when);
        } finally {
            gating--;
        }
    }

    private List<AbstractInsnNode> definitions(final SourceValue v) {
        final List<AbstractInsnNode> defs = new ArrayList<>(v.insns);
        if (defs.size() > 1 && defs.stream().anyMatch(x -> !(x instanceof IincInsnNode))) {
            defs.removeIf(x -> x instanceof IincInsnNode);
        }
        defs.sort(Comparator.comparingInt(w.m.instructions::indexOf));
        return defs;
    }

    private Term insn(final AbstractInsnNode in) {
        if (!building.add(in)) {
            return new Unknown("loop");
        }
        try {
            return w.built.build(in);
        } finally {
            building.remove(in);
        }
    }

    private List<List<Condition>> conditionsAt(final List<Integer> defs) {
        return defs.stream()
                .flatMap(i -> w.reaching.reach(i).stream())
                .collect(Collectors.toList());
    }

    private static boolean isTooLarge(final List<List<Condition>> dnf) {
        return dnf.size() > MOST_WAYS || dnf.stream().anyMatch(conj -> conj.size() > MOST_CONDITIONS);
    }
}
