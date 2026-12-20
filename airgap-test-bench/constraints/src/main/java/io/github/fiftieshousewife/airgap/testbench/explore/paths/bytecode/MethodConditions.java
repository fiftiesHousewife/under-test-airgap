package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.flow.ControlFlow;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Dependence;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Reach;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * The conditions under which each of a method's instructions runs, from the method's start: one list for each way to
 * it, each list the conditions of the branches that way passes, nearest first. A side of a branch that can only throw
 * is no way past the branch, so a check that throws is passed by what follows, not a condition it is under.
 */
public final class MethodConditions {

    static final int MOST_WAYS = 16;

    private final String owner;
    private final MethodNode method;
    private final Reach reach;
    private final BranchConditions branches;
    private final MethodExpressions expressions;
    private final Map<Integer, List<List<Condition>>> ways = new HashMap<>();

    private MethodConditions(final String owner, final MethodNode method, final MethodExpressions expressions)
            throws AnalyzerException {
        this.owner = owner;
        this.method = method;
        this.reach = new Reach(ControlFlow.ofReturning(owner, method));
        this.branches = new BranchConditions(method, expressions);
        this.expressions = expressions;
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return the conditions of its instructions
     * @throws AnalyzerException if the method's bytecode can't be analysed
     */
    public static MethodConditions of(final String owner, final MethodNode method) throws AnalyzerException {
        return of(owner, method, KnownValues.NONE);
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @param knownValues what each call the method makes returns, where that is known
     * @return the conditions of its instructions
     * @throws AnalyzerException if the method's bytecode can't be analysed
     */
    public static MethodConditions of(final String owner, final MethodNode method, final KnownValues knownValues)
            throws AnalyzerException {
        final MethodExpressions expressions = MethodExpressions.of(owner, method);
        final MethodConditions conditions = new MethodConditions(owner, method, expressions);
        expressions.conditionsFrom(conditions, knownValues);
        return conditions;
    }

    /** @return the internal name of the method's class */
    public String getOwner() {
        return owner;
    }

    /** @return the method */
    public MethodNode getMethod() {
        return method;
    }

    /** @return the expressions of the method's values, each merge holding the conditions of its branches */
    public MethodExpressions getExpressions() {
        return expressions;
    }

    /**
     * @param at an instruction's index
     * @return each way to it, at most 16, as the conditions that hold on it
     */
    public List<List<Condition>> of(final int at) {
        final List<List<Condition>> known = ways.get(at);
        if (known != null) {
            return known;
        }
        final List<List<Condition>> found = new ArrayList<>();
        for (final List<Dependence> path : reach.paths(at, MOST_WAYS)) {
            final List<Condition> conditions = new ArrayList<>();
            path.forEach(way -> branches.of(way).ifPresent(conditions::add));
            found.add(conditions);
        }
        final List<List<Condition>> kept = Collections.unmodifiableList(found);
        ways.put(at, kept);
        return kept;
    }
}
