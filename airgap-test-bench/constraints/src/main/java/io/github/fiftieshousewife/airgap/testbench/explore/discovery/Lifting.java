package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

// A callee's checks put in its caller's terms at one call site: a parameter becomes the value the site gives it, and a
// field of the object called on becomes the value a call along the receiver chain set it from, each builder method
// that returns its own object passing on to its receiver. A value the site or the chain doesn't show is checked; a
// field of another object keeps its name and the calls made on it, so a test of it is still one of that object's state
final class Lifting {

    private static final int MOST_STEPS = 12;
    private final Origins origins;
    private final Function<AbstractInsnNode, Optional<Summary>> summaries;

    Lifting(final Origins origins, final Function<AbstractInsnNode, Optional<Summary>> summaries) {
        this.origins = origins;
        this.summaries = summaries;
    }

    List<Check> lift(final List<Check> path, final CallSite site) {
        return path.stream().map(check -> new Check(lift(check.getLeft(), site), check.getOperator(),
                lift(check.getRight(), site))).collect(Collectors.toList());
    }

    // The value, and the value an equality compared it with, each in the caller's terms
    private Origin lift(final Origin origin, final CallSite site) {
        final Origin lifted = liftedValue(origin, site);
        return origin.getAgainst() == null ? lifted
                : lifted.toBuilder().against(lift(origin.getAgainst(), site)).build();
    }

    private Origin liftedValue(final Origin origin, final CallSite site) {
        if (origin.getParameter() >= 0) {
            return site.argument(origins, origin.getParameter()).map(value -> passed(value, origin))
                    .orElseGet(() -> Origin.builder().build());
        }
        if (origin.getField() != null) {
            return fieldOf(site, origin.getField()).map(value -> passed(value, origin))
                    .orElseGet(() -> unplaced(origin));
        }
        return origin;
    }

    // A call on the caller's own object leaves the field the caller's; else the receiver chain shows what set it
    private Optional<Origin> fieldOf(final CallSite site, final String field) {
        final Optional<AbstractInsnNode> receiver = site.objectCalledOn(origins);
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
        final CallSite site = CallSite.of(chained.get()).orElseThrow(IllegalStateException::new);
        final Integer place = summary.get().getStores().get(field);
        if (place != null) {
            return site.argument(origins, place);
        }
        return summary.get().isReturnsThis() ? stored(site.objectCalledOn(origins), field, steps + 1)
                : Optional.empty();
    }

    private static Origin passed(final Origin value, final Origin through) {
        final List<String> calls = new ArrayList<>(value.getCalls());
        calls.addAll(through.getCalls());
        return value.toBuilder().calls(calls).build();
    }

    private static Origin unplaced(final Origin origin) {
        return Origin.builder().field(origin.getField()).calls(origin.getCalls()).build();
    }

    private static boolean isThis(final AbstractInsnNode loaded) {
        return loaded.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) loaded).var == 0;
    }
}
