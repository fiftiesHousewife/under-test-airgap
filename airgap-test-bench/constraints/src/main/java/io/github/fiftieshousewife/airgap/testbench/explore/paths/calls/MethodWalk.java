package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Run;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Summary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodSites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.OwnSites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Texts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.WrongTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
    private final KeptPaths kept;

    MethodWalk(final Summaries summaries, final MethodConditions conditions, final int depth) {
        this.summaries = summaries;
        this.conditions = conditions;
        this.method = conditions.getMethod();
        this.depth = depth;
        this.made = new MadeArguments(summaries, conditions, depth);
        this.lambdas = new LambdaRuns(summaries, conditions, depth);
        this.uses = new LambdaUses(conditions, lambdas);
        this.kept = new KeptPaths(summaries.getShared(), summaries::limitReached,
                Texts.simple(conditions.getOwner()) + "." + method.name);
    }

    Summary summary() throws AnalyzerException {
        for (final Site site : clientErrors(MethodSites.of(conditions, summaries::superclassOf))) {
            final Site filled = site.toBuilder().failure(made.filled(site.getFailure())).build();
            kept.addAll(OwnSites.waysTo(conditions, summaries.coded(filled)));
        }
        kept.addAll(new Accumulated(conditions).of(kept.paths()));
        kept.addAll(WrongTypes.of(conditions));
        kept.addAll(new ErrorReports(conditions, summaries.getErrorTypes()).of());
        calledByEach();
        kept.addAll(uses.madeHere());
        return Summary.builder()
                .paths(kept.paths())
                .returned(Returns.of(conditions))
                .stored(new Stores(summaries, conditions, depth).of())
                .supplied(supplied())
                .runs(uses.getRuns())
                .build();
    }

    private List<PathTo> supplied() {
        final List<PathTo> paths = new ArrayList<>();
        for (final Site site : clientErrors(MethodSites.returned(conditions))) {
            conditions.of(site.getAt()).forEach(way -> paths.add(new PathTo(way, site)));
        }
        return paths;
    }

    // Only the sites where the application turns a request down, as the spike of the explorer's core keeps: a throw
    // that ends as a server error is no rule the request meets, and is traced when it happens
    private List<Site> clientErrors(final List<Site> sites) {
        return sites.stream()
                .filter(summaries::isClientError)
                .collect(Collectors.toList());
    }

    // The ways through what each instruction runs, until the method holds as many as it keeps
    private void calledByEach() throws AnalyzerException {
        for (int at = 0; at < method.instructions.size() && !kept.isFull(); at++) {
            called(method.instructions.get(at), at);
        }
    }

    // The ways through what an instruction runs: a method it calls, a lambda it makes, or a lambda it calls
    private void called(final AbstractInsnNode instruction, final int at) throws AnalyzerException {
        if (instruction instanceof InvokeDynamicInsnNode) {
            uses.made(conditions.getExpressions().onStack(at + 1, 0), at);
            return;
        }
        if (!(instruction instanceof MethodInsnNode)) {
            return;
        }
        final CallOf call = Actuals.at(conditions, (MethodInsnNode) instruction, at);
        uses.called(call, (MethodInsnNode) instruction, at);
        if (call.getReceiver() instanceof Lambda) {
            kept.addAll(lambdas.called(call, at));
            return;
        }
        for (final Called target : summaries.targetsOf(new Called(call.getOwner(), call.getName(),
                call.getDescriptor()))) {
            liftedFrom(summaries.of(target, depth + 1), (MethodInsnNode) instruction, at);
        }
    }

    private void liftedFrom(final Summary callee, final MethodInsnNode call, final int at)
            throws AnalyzerException {
        if (callee.getPaths().isEmpty() && callee.getRuns().isEmpty()) {
            return;
        }
        final Substitution actual = actuals(call, at);
        for (final List<Condition> way : conditions.of(at)) {
            liftedAlong(callee, actual, way);
        }
    }

    // The callee's ways, and the lambdas it runs, each continued back along one way to the call
    private void liftedAlong(final Summary callee, final Substitution actual, final List<Condition> way)
            throws AnalyzerException {
        for (final PathTo path : callee.getPaths()) {
            if (kept.isFull()) {
                return;
            }
            kept.add(path.from(actual, way));
        }
        for (final Run run : callee.getRuns()) {
            kept.addAll(uses.ranByCallee(run.from(actual, way)));
        }
    }

    // The callee's parameters' values, each object this method made given what its constructor stored
    private Substitution actuals(final MethodInsnNode call, final int at) throws AnalyzerException {
        final Map<Integer, Expression> slots = Actuals.slots(Actuals.at(conditions, call, at));
        for (final Map.Entry<Integer, Expression> slot : slots.entrySet()) {
            slot.setValue(made.filled(slot.getValue()));
        }
        return Actuals.of(slots);
    }
}
