package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

// A callee's checks put in its caller's terms at one call: a parameter becomes the argument the call passes, and a
// field of the object called on becomes the value a call along the receiver chain set it from, each builder method
// that returns its own object passing on to its receiver. A field the chain doesn't show is checked
final class Lifting {

    private static final int MOST_STEPS = 12;
    private final Origins origins;
    private final Function<MethodInsnNode, Optional<Summary>> summaries;

    Lifting(final Origins origins, final Function<MethodInsnNode, Optional<Summary>> summaries) {
        this.origins = origins;
        this.summaries = summaries;
    }

    List<Check> lift(final List<Check> path, final MethodInsnNode call) {
        return path.stream().map(check -> new Check(lift(check.getLeft(), call), check.getOperator(),
                lift(check.getRight(), call))).collect(Collectors.toList());
    }

    private Origin lift(final Origin origin, final MethodInsnNode call) {
        if (origin.getParameter() >= 0) {
            return passed(argument(call, origin.getParameter()), origin);
        }
        if (origin.getField() != null) {
            return fieldOf(call, origin.getField()).map(value -> passed(value, origin))
                    .orElseGet(() -> Origin.builder().build());
        }
        return origin;
    }

    // A call on the caller's own object leaves the field the caller's; else the receiver chain shows what set it
    private Optional<Origin> fieldOf(final MethodInsnNode call, final String field) {
        final Optional<AbstractInsnNode> receiver = origins.source(call, arguments(call));
        return receiver.filter(Lifting::isThis).isPresent() ? Optional.of(Origin.builder().field(field).build())
                : stored(receiver, field, 0);
    }

    private Optional<Origin> stored(final Optional<AbstractInsnNode> receiver, final String field, final int steps) {
        final Optional<MethodInsnNode> chained = receiver.filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast);
        final Optional<Summary> summary = chained.flatMap(summaries);
        if (!summary.isPresent() || steps > MOST_STEPS) {
            return Optional.empty();
        }
        final Integer place = summary.get().getStores().get(field);
        if (place != null) {
            return Optional.of(argument(chained.get(), place));
        }
        return summary.get().isReturnsThis()
                ? stored(origins.source(chained.get(), arguments(chained.get())), field, steps + 1) : Optional.empty();
    }

    private Origin argument(final MethodInsnNode call, final int place) {
        return origins.onStack(call, arguments(call) - 1 - place);
    }

    private static Origin passed(final Origin value, final Origin through) {
        final List<String> calls = new ArrayList<>(value.getCalls());
        calls.addAll(through.getCalls());
        return value.toBuilder().calls(calls).build();
    }

    private static int arguments(final MethodInsnNode call) {
        return Type.getArgumentTypes(call.desc).length;
    }

    private static boolean isThis(final AbstractInsnNode loaded) {
        return loaded.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) loaded).var == 0;
    }
}
