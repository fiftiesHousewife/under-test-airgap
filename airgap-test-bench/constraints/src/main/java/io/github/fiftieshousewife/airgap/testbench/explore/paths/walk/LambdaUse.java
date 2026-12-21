package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.DeferredCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// When a lambda runs: one passed to an optional's orElseThrow or orElseGet just after it is made runs only when the
// optional is empty, and one passed on to the application's own method runs where that method calls it
final class LambdaUse {

    private static final int NEAR = 6;
    private static final Const NULL = new Const(null);

    private final MethodWalk w;

    LambdaUse(final MethodWalk w) {
        this.w = w;
    }

    // The first ways to a call of a lambda or interface parameter, kept with the call
    Stream<List<Condition>> firstWays(final List<List<Condition>> ways) {
        final int most = w.g.limits.getDeferredWays();
        if (ways.size() > most) {
            w.reached("deferredWays", most, "a lambda's call kept on the first ways to it only");
        }
        return ways.stream().limit(most);
    }

    void defer(final DeferredCall d) {
        if (w.deferred.size() < w.g.limits.getDeferredCalls()) {
            w.deferred.add(d);
        } else {
            w.reached("deferredCalls", w.g.limits.getDeferredCalls(), "a lambda's call not kept");
        }
    }

    List<Condition> after(final int i) {
        return IntStream.range(i + 1, Math.min(i + NEAR, w.m.instructions.size()))
                .filter(this::isOrElse)
                .boxed()
                .findFirst()
                .map(j -> Collections.singletonList(isEmpty(j)))
                .orElse(Collections.emptyList());
    }

    boolean isPassedOn(final int i, final Handle h) {
        return callsAfter(i).anyMatch(j -> takes(j, h));
    }

    private IntStream callsAfter(final int i) {
        return IntStream.range(i + 1, w.m.instructions.size())
                .filter(j -> w.m.instructions.get(j) instanceof MethodInsnNode && w.flow.isLive(j));
    }

    // A call through a functional interface may run a lambda passed in; a collection's or a JSON value's never does
    static boolean mayRunALambda(final String owner) {
        return owner.startsWith("java/util/function/")
                || !owner.startsWith("java/util/") && !owner.startsWith("com/google/gson/");
    }

    // The item a lambda made here is given, where a stream or a list of the body's items runs it
    Optional<Term> itemOf(final int i, final Handle h) {
        return callsAfter(i).filter(j -> passes(j, h))
                .boxed()
                .findFirst()
                .map(this::receiverAt)
                .map(LambdaUse::items)
                .map(FirstItem::new);
    }

    private boolean takes(final int j, final Handle h) {
        return w.g.classes.names().contains(((MethodInsnNode) w.m.instructions.get(j)).owner) && passes(j, h);
    }

    private boolean passes(final int j, final Handle h) {
        final MethodInsnNode call = (MethodInsnNode) w.m.instructions.get(j);
        return w.values.args(j, call.desc)
                .stream()
                .anyMatch(a -> a instanceof LambdaOf && isOf((LambdaOf) a, h));
    }

    private Term receiverAt(final int j) {
        final MethodInsnNode call = (MethodInsnNode) w.m.instructions.get(j);
        return call.getOpcode() == Opcodes.INVOKESTATIC ? null
                : w.values.top(j, Type.getArgumentTypes(call.desc).length);
    }

    // The body's list a stream was taken of, or the list itself; of a list that is either null or the body's, the
    // body's, as a stream of null never runs
    private static Term items(final Term receiver) {
        final boolean stream = receiver instanceof CallTo && "stream".equals(((CallTo) receiver).getName());
        final Term list = notNull(stream ? ((CallTo) receiver).getReceiver() : receiver);
        return list instanceof BodyRead || list instanceof FirstItem ? list : null;
    }

    private static Term notNull(final Term t) {
        if (!(t instanceof Merge)) {
            return t;
        }
        final List<Term> values = ((Merge) t).getValues()
                .stream()
                .filter(v -> !NULL.equals(v))
                .collect(Collectors.toList());
        return values.size() == 1 ? values.get(0) : t;
    }

    private static boolean isOf(final LambdaOf lambda, final Handle h) {
        return lambda.getOwner().equals(h.getOwner()) && lambda.getName().equals(h.getName())
                && lambda.getDescriptor().equals(h.getDesc());
    }

    private boolean isOrElse(final int j) {
        final AbstractInsnNode in = w.m.instructions.get(j);
        return in instanceof MethodInsnNode && w.flow.isLive(j) && isOrElse(((MethodInsnNode) in).name);
    }

    private static boolean isOrElse(final String name) {
        return "orElseThrow".equals(name) || "orElseGet".equals(name);
    }

    private Condition isEmpty(final int j) {
        final CallTo empty = CallTo.builder()
                .owner(((MethodInsnNode) w.m.instructions.get(j)).owner)
                .name("isEmpty")
                .descriptor("()Z")
                .receiver(w.values.top(j, 1))
                .arguments(Collections.emptyList())
                .build();
        return new Condition("==", empty, new Const(1));
    }
}
