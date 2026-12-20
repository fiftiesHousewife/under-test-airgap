package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Run;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Summary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Caught;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodSites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.WrongTypes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// One method's summary: the ways to its own sites, then each callee's ways in this method's terms, continued back
// through the conditions on the way to the call
final class MethodWalk {

    private final Summaries summaries;
    private final MethodConditions conditions;
    private final MethodNode method;
    private final int depth;
    private final MadeArguments made;
    private final LambdaRuns lambdas;
    private final LambdaUses uses;

    MethodWalk(final Summaries summaries, final MethodConditions conditions, final int depth) {
        this.summaries = summaries;
        this.conditions = conditions;
        this.method = conditions.getMethod();
        this.depth = depth;
        this.made = new MadeArguments(summaries, conditions, depth);
        this.lambdas = new LambdaRuns(summaries, conditions, depth);
        this.uses = new LambdaUses(conditions, lambdas);
    }

    Summary summary() throws AnalyzerException {
        final List<PathTo> paths = new ArrayList<>();
        for (final Site site : MethodSites.of(conditions, summaries::superclassOf)) {
            paths.addAll(waysTo(summaries.coded(site.toBuilder().failure(made.filled(site.getFailure())).build())));
        }
        paths.addAll(new Accumulated(conditions).of(new ArrayList<>(paths)));
        paths.addAll(WrongTypes.of(conditions));
        paths.addAll(new ErrorReports(conditions, summaries.getErrorTypes()).of());
        for (int at = 0; at < method.instructions.size(); at++) {
            paths.addAll(called(method.instructions.get(at), at));
        }
        paths.addAll(uses.madeHere());
        return Summary.builder()
                .paths(KeptPaths.of(paths, summaries::limitReached))
                .returned(Returns.of(conditions))
                .stored(new Stores(summaries, conditions, depth).of())
                .supplied(supplied())
                .runs(uses.getRuns())
                .build();
    }

    // The ways to a site of this method's own, each holding, in a catch block, that one call in the try block threw
    private List<PathTo> waysTo(final Site site) {
        final List<Condition> threw = Caught.of(conditions, site.getAt());
        final List<PathTo> ways = new ArrayList<>();
        for (final List<Condition> way : conditions.of(site.getAt())) {
            if (threw.isEmpty()) {
                ways.add(new PathTo(way, site));
            }
            threw.forEach(call -> ways.add(new PathTo(withFirst(call, way), site)));
        }
        return ways;
    }

    private static List<Condition> withFirst(final Condition first, final List<Condition> rest) {
        final List<Condition> all = new ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return all;
    }

    private List<PathTo> supplied() {
        final List<PathTo> paths = new ArrayList<>();
        for (final Site site : MethodSites.returned(conditions)) {
            conditions.of(site.getAt()).forEach(way -> paths.add(new PathTo(way, site)));
        }
        return paths;
    }

    // The ways through what an instruction runs: a method it calls, a lambda it makes, or a lambda it calls
    private List<PathTo> called(final AbstractInsnNode instruction, final int at) throws AnalyzerException {
        if (instruction instanceof InvokeDynamicInsnNode) {
            uses.made(conditions.getExpressions().onStack(at + 1, 0), at);
            return Collections.emptyList();
        }
        if (!(instruction instanceof MethodInsnNode)) {
            return Collections.emptyList();
        }
        final CallOf call = Actuals.at(conditions, (MethodInsnNode) instruction, at);
        uses.called(call, (MethodInsnNode) instruction, at);
        return call.getReceiver() instanceof Lambda ? lambdas.called(call, at)
                : lifted((MethodInsnNode) instruction, at);
    }

    private List<PathTo> lifted(final MethodInsnNode call, final int at) throws AnalyzerException {
        final List<PathTo> lifted = new ArrayList<>();
        for (final Called target : summaries.targetsOf(new Called(call.owner, call.name, call.desc))) {
            lifted.addAll(liftedFrom(summaries.of(target, depth + 1), call, at));
        }
        return lifted;
    }

    private List<PathTo> liftedFrom(final Summary callee, final MethodInsnNode call, final int at)
            throws AnalyzerException {
        final List<PathTo> lifted = new ArrayList<>();
        if (callee.getPaths().isEmpty() && callee.getRuns().isEmpty()) {
            return lifted;
        }
        final Substitution actual = actuals(call, at);
        for (final List<Condition> way : conditions.of(at)) {
            callee.getPaths().forEach(path -> lifted.add(path.from(actual, way)));
            for (final Run run : callee.getRuns()) {
                lifted.addAll(uses.ranByCallee(run.from(actual, way)));
            }
        }
        return lifted;
    }

    // The callee's parameters' values, each object this method made given what its constructor stored
    private Substitution actuals(final MethodInsnNode call, final int at) throws AnalyzerException {
        final Map<Integer, Expression> slots = Actuals.slots(Actuals.at(conditions, call, at));
        for (final Map.Entry<Integer, Expression> slot : slots.entrySet()) {
            slot.setValue(made.filled(slot.getValue()));
        }
        return Actuals.of(slots, summaries.knownValues(depth));
    }
}
