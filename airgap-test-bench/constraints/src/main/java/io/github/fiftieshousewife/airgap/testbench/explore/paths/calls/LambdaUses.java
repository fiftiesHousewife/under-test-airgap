package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Run;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Where one method's lambdas run: a lambda a callee calls runs there, under the callee's conditions; one no callee
// runs runs where it is made. A call on an interface the method's caller passes in is kept, as the caller may pass a
// lambda for it
final class LambdaUses {

    private final MethodConditions conditions;
    private final LambdaRuns lambdas;
    private final List<Run> runs = new ArrayList<>();
    private final Map<Lambda, Integer> madeAt = new LinkedHashMap<>();
    private final Set<Lambda> runByCallees = new HashSet<>();

    LambdaUses(final MethodConditions conditions, final LambdaRuns lambdas) {
        this.conditions = conditions;
        this.lambdas = lambdas;
    }

    void made(final Expression value, final int at) {
        if (value instanceof Lambda) {
            madeAt.putIfAbsent((Lambda) value, at);
        }
    }

    void called(final CallOf call, final MethodInsnNode instruction, final int at) {
        if (call.getReceiver() instanceof Parameter && instruction.getOpcode() == Opcodes.INVOKEINTERFACE) {
            conditions.of(at).forEach(way -> runs.add(new Run(way, call)));
        }
    }

    // A callee's call on what this method passed it: a lambda's body run there, or a call on this method's own
    // parameter, kept for its callers
    List<PathTo> ranByCallee(final Run run) throws AnalyzerException {
        final Expression receiver = run.getCall().getReceiver();
        if (receiver instanceof Lambda) {
            runByCallees.add((Lambda) receiver);
            return lambdas.calledUnder(run.getCall(), Collections.singletonList(run.getConditions()));
        }
        if (receiver instanceof Parameter) {
            runs.add(run);
        }
        return Collections.emptyList();
    }

    List<PathTo> madeHere() throws AnalyzerException {
        final List<PathTo> paths = new ArrayList<>();
        for (final Map.Entry<Lambda, Integer> each : madeAt.entrySet()) {
            if (!runByCallees.contains(each.getKey())) {
                paths.addAll(lambdas.made(each.getKey(), each.getValue()));
            }
        }
        return paths;
    }

    List<Run> getRuns() {
        return Collections.unmodifiableList(runs);
    }
}
