package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

// One method's control flow: each instruction's frame and successors, and the instructions every way out of each
// passes. A way out that returns counts before one that throws, so a check's error branch isn't taken as on every path.
@SuppressFBWarnings(value = "UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR",
        justification = "Set by analyse and postDominators, which the walk calls before reading them")
public final class Flow {

    private final List<Set<Integer>> succ = new ArrayList<>();
    private final MethodNode m;
    private Frame<SourceValue>[] frames;
    private BitSet[] pdom;
    private BitSet normal;

    public Flow(final MethodNode m) {
        this.m = m;
    }

    public void analyse(final String owner, final boolean withEdges) throws AnalyzerException {
        IntStream.range(0, m.instructions.size()).forEach(ignored -> succ.add(new TreeSet<>()));
        frames = (withEdges ? new EdgeRecorder() : new Analyzer<>(new SourceInterpreter())).analyze(owner, m);
    }

    public MethodNode method() {
        return m;
    }

    public boolean isLive(final int i) {
        return frames[i] != null;
    }

    public Frame<SourceValue> frame(final int i) {
        return frames[i];
    }

    public Set<Integer> successors(final int i) {
        return succ.get(i);
    }

    /** Whether every way out of {@code from} passes {@code x}, once {@link #postDominators()} has run. */
    public boolean postDominates(final int x, final int from) {
        return pdom[from].get(x);
    }

    public void postDominators() {
        final int n = m.instructions.size();
        pdom = new BitSet[n + 1];
        final BitSet all = new BitSet(n + 1);
        all.set(0, n + 1);
        for (int i = 0; i < n; i++) {
            pdom[i] = (BitSet) all.clone();
        }
        pdom[n] = new BitSet(n + 1);
        pdom[n].set(n);
        normal = returning(n);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = n - 1; i >= 0; i--) {
                changed |= narrowed(i, n);
            }
        }
    }

    private Set<Integer> exits(final int i) {
        if (OpcodeNames.ends(m.instructions.get(i).getOpcode()) || succ.get(i).isEmpty()) {
            return Collections.singleton(m.instructions.size());
        }
        return succ.get(i);
    }

    private BitSet returning(final int n) {
        final BitSet reaches = new BitSet(n + 1);
        reaches.set(n);
        boolean grew = true;
        while (grew) {
            grew = grown(n, reaches);
        }
        return reaches;
    }

    private boolean grown(final int n, final BitSet reaches) {
        boolean grew = false;
        for (int i = n - 1; i >= 0; i--) {
            if (!reaches.get(i) && reachesReturn(i, reaches)) {
                reaches.set(i);
                grew = true;
            }
        }
        return grew;
    }

    private boolean reachesReturn(final int i, final BitSet reaches) {
        final int op = m.instructions.get(i).getOpcode();
        return OpcodeNames.isReturn(op) || op != Opcodes.ATHROW && succ.get(i).stream().anyMatch(reaches::get);
    }

    private boolean narrowed(final int i, final int n) {
        final BitSet next = meet(exits(i), n);
        next.set(i);
        if (next.equals(pdom[i])) {
            return false;
        }
        pdom[i] = next;
        return true;
    }

    private BitSet meet(final Set<Integer> out, final int n) {
        final boolean anyNormal = out.stream().anyMatch(normal::get);
        return out.stream()
                .filter(s -> !anyNormal || normal.get(s))
                .map(s -> (BitSet) pdom[s].clone())
                .reduce(Flow::and)
                .orElseGet(() -> new BitSet(n + 1));
    }

    private static BitSet and(final BitSet a, final BitSet b) {
        a.and(b);
        return a;
    }

    // An analyser that keeps each edge it follows as the instruction's successor
    private final class EdgeRecorder extends Analyzer<SourceValue> {

        EdgeRecorder() {
            super(new SourceInterpreter());
        }

        @Override
        protected void newControlFlowEdge(final int i, final int s) {
            succ.get(i).add(s);
        }
    }
}
