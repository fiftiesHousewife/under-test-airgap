package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects.StackCopies;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The term each value on the stack stands for, built from the instructions that set it; a value set in several places
// is a merge of every value, each with the conditions it is set under
final class Values {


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
        return CallTo.bySlot(desc, isStatic ? null : top(i, Type.getArgumentTypes(desc).length), args(i, desc));
    }

    // Where the value on top of the stack was last made: the instruction that pushed it, or that stored the local read
    int madeAt(final int i) {
        final Frame<SourceValue> f = w.flow.frame(i);
        return latest(f.getStack(f.getStackSize() - 1));
    }

    private int latest(final SourceValue v) {
        return v.insns.stream()
                .mapToInt(x -> x.getOpcode() == Opcodes.ALOAD ? latest(local(x)) : w.m.instructions.indexOf(x))
                .max()
                .orElse(-1);
    }

    private SourceValue local(final AbstractInsnNode load) {
        return w.flow.frame(w.m.instructions.indexOf(load)).getLocal(((VarInsnNode) load).var);
    }

    int line(final int i) {
        for (AbstractInsnNode x = w.m.instructions.get(i); x != null; x = x.getPrevious()) {
            if (x instanceof LineNumberNode) {
                return ((LineNumberNode) x).line;
            }
        }
        return -1;
    }

    Term value(final SourceValue copied) {
        final SourceValue v = StackCopies.original(w.flow, copied);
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
        final boolean deep = building.size() > w.g.limits.getValueDepth();
        if (deep) {
            w.reached("valueDepth", w.g.limits.getValueDepth(), "a value built from values too deep is unknown");
        }
        return deep;
    }

    Term gated(final List<Term> xs, final List<List<Integer>> at) {
        if (gating > w.g.limits.getGatingDepth()) {
            w.reached("gatingDepth", w.g.limits.getGatingDepth(), "a merge in a merge's conditions kept no conditions");
            return new Merge(xs);
        }
        gating++;
        try {
            final List<List<List<Condition>>> when = new ArrayList<>();
            for (final List<Integer> defs : at) {
                when.add(conditionsAt(defs));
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
            return Unknown.LOOP;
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
}
