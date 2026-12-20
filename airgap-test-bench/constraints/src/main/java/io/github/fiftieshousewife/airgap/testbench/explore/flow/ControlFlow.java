package io.github.fiftieshousewife.airgap.testbench.explore.flow;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;

/**
 * A method's control flow, by instruction index: each instruction's successors, exception edges left out, and its
 * post-dominators, the instructions every path from it to the method's end passes. A return or a throw ends a path.
 */
public final class ControlFlow {

    private final List<Set<Integer>> successors;
    private final BitSet[] postDominators;

    private ControlFlow(final List<Set<Integer>> successors, final BitSet[] postDominators) {
        this.successors = successors;
        this.postDominators = postDominators;
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return its control flow
     * @throws AnalyzerException if the method's bytecode can't be analysed
     */
    public static ControlFlow of(final String owner, final MethodNode method) throws AnalyzerException {
        final BitSet reached = new BitSet();
        final List<Set<Integer>> edges = edges(owner, method, reached);
        return new ControlFlow(edges, PostDominators.of(edges, reached));
    }

    /**
     * The same flow, with post-dominators counted over the paths that return: where an instruction has a successor
     * from which the method can return, its successors that can only end in a throw are left out. A side of a branch
     * that only throws is then no way past it, so a check that throws is one later instructions pass, not a condition
     * they are under; an instruction on that side still depends on the branch.
     *
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return its control flow
     * @throws AnalyzerException if the method's bytecode can't be analysed
     */
    public static ControlFlow ofReturning(final String owner, final MethodNode method) throws AnalyzerException {
        final BitSet reached = new BitSet();
        final List<Set<Integer>> edges = edges(owner, method, reached);
        return new ControlFlow(edges, PostDominators.of(Returning.of(edges, method), reached));
    }

    private static List<Set<Integer>> edges(final String owner, final MethodNode method, final BitSet reached)
            throws AnalyzerException {
        final List<Set<Integer>> edges = new ArrayList<>();
        for (int each = 0; each < method.instructions.size(); each++) {
            edges.add(new LinkedHashSet<>());
        }
        final Analyzer<BasicValue> analyzer = new Analyzer<BasicValue>(new BasicInterpreter()) {
            @Override
            protected void newControlFlowEdge(final int instruction, final int successor) {
                edges.get(instruction).add(successor);
            }
        };
        final Object[] frames = analyzer.analyze(owner, method);
        for (int each = 0; each < frames.length; each++) {
            reached.set(each, frames[each] != null);
        }
        return edges;
    }

    /** @return how many instructions the method has */
    public int size() {
        return successors.size();
    }

    /**
     * @param at an instruction's index
     * @return the instructions that can follow it, in the order the analysis found them
     */
    public List<Integer> successorsOf(final int at) {
        return Collections.unmodifiableList(new ArrayList<>(successors.get(at)));
    }

    /**
     * @param later an instruction's index
     * @param earlier another's
     * @return whether every path from {@code earlier} to the method's end passes {@code later}
     */
    public boolean postDominates(final int later, final int earlier) {
        return postDominators[earlier] != null && postDominators[earlier].get(later);
    }
}
