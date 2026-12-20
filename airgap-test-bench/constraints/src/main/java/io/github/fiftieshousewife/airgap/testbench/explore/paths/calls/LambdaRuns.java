package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Summary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// A lambda's body run in the method that makes or calls it: where it is made, with what it captured, and only when
// the optional it is given to is empty if it is given to orElseThrow or orElseGet; and where a functional call is made
// on it, with the call's arguments too
final class LambdaRuns {

    private static final int MOST_AHEAD = 6;
    private final Summaries summaries;
    private final MethodConditions conditions;
    private final int depth;

    LambdaRuns(final Summaries summaries, final MethodConditions conditions, final int depth) {
        this.summaries = summaries;
        this.conditions = conditions;
        this.depth = depth;
    }

    List<PathTo> made(final Lambda lambda, final int at) throws AnalyzerException {
        if (isCalledHere(lambda)) {
            return Collections.emptyList();
        }
        final List<Condition> used = usedWhen(at);
        final Summary body = bodyOf(lambda);
        final List<PathTo> ways = new ArrayList<>(body.getPaths());
        if (!used.isEmpty()) {
            ways.addAll(body.getSupplied());
        }
        return lifted(ways, slots(lambda, Collections.emptyList()), prefixed(used, at));
    }

    List<PathTo> called(final CallOf call, final int at) throws AnalyzerException {
        return calledUnder(call, conditions.of(at));
    }

    // A lambda run by a method this one passes it to, with the conditions on the way there
    List<PathTo> calledUnder(final CallOf call, final List<List<Condition>> befores) throws AnalyzerException {
        final Lambda lambda = (Lambda) call.getReceiver();
        return lifted(bodyOf(lambda).getPaths(), slots(lambda, call.getArguments()), befores);
    }

    // A lambda this method calls runs where it is called, with the call's arguments known
    private boolean isCalledHere(final Lambda lambda) {
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final AbstractInsnNode each = conditions.getMethod().instructions.get(at);
            if (each instanceof MethodInsnNode
                    && lambda.equals(Actuals.at(conditions, (MethodInsnNode) each, at).getReceiver())) {
                return true;
            }
        }
        return false;
    }

    private Summary bodyOf(final Lambda lambda) throws AnalyzerException {
        return summaries.of(new Called(lambda.getOwner(), lambda.getName(), lambda.getDescriptor()), depth + 1);
    }

    private List<List<Condition>> prefixed(final List<Condition> used, final int at) {
        final List<List<Condition>> ways = new ArrayList<>();
        for (final List<Condition> way : conditions.of(at)) {
            final List<Condition> before = new ArrayList<>(used);
            before.addAll(way);
            ways.add(before);
        }
        return ways;
    }

    private List<PathTo> lifted(final List<PathTo> ways, final Map<Integer, Expression> slots,
            final List<List<Condition>> befores) {
        final List<PathTo> paths = new ArrayList<>();
        for (final List<Condition> before : befores) {
            ways.forEach(path -> paths.add(path.from(Actuals.of(slots, summaries.knownValues(depth)), before)));
        }
        return paths;
    }

    // The body's parameters: what the lambda captured, then the call's arguments, from slot 0 where the body is an
    // instance method, the object it runs on being the first value captured
    private static Map<Integer, Expression> slots(final Lambda lambda, final List<Expression> arguments) {
        final List<Expression> values = new ArrayList<>(lambda.getCaptured());
        values.addAll(arguments);
        final Map<Integer, Expression> slots = new HashMap<>();
        int slot = 0;
        int next = 0;
        if (!lambda.isBodyStatic() && !values.isEmpty()) {
            slots.put(slot++, values.get(next++));
        }
        for (final Type type : Type.getArgumentTypes(lambda.getDescriptor())) {
            if (next < values.size()) {
                slots.put(slot, values.get(next++));
            }
            slot += type.getSize();
        }
        return slots;
    }

    private List<Condition> usedWhen(final int at) {
        final int last = Math.min(at + MOST_AHEAD, conditions.getMethod().instructions.size());
        for (int each = at + 1; each < last; each++) {
            final AbstractInsnNode instruction = conditions.getMethod().instructions.get(each);
            if (instruction instanceof MethodInsnNode && isOrElse((MethodInsnNode) instruction)) {
                return Collections.singletonList(new Condition("==", CallOf.builder()
                        .owner(((MethodInsnNode) instruction).owner)
                        .name("isEmpty")
                        .descriptor("()Z")
                        .receiver(conditions.getExpressions().onStack(each, 1))
                        .build(), new Constant(1)));
            }
        }
        return Collections.emptyList();
    }

    private static boolean isOrElse(final MethodInsnNode call) {
        return "orElseThrow".equals(call.name) || "orElseGet".equals(call.name);
    }
}
