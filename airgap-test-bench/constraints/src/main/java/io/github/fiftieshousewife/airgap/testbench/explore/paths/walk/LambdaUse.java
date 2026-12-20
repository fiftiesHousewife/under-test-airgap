package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// When a lambda runs: one passed to an optional's orElseThrow or orElseGet just after it is made runs only when the
// optional is empty, and one passed on to the application's own method runs where that method calls it
final class LambdaUse {

    private static final int NEAR = 6;

    private final MethodWalk w;

    LambdaUse(final MethodWalk w) {
        this.w = w;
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
        return IntStream.range(i + 1, w.m.instructions.size())
                .filter(j -> w.m.instructions.get(j) instanceof MethodInsnNode && w.flow.isLive(j))
                .anyMatch(j -> takes(j, h));
    }

    private boolean takes(final int j, final Handle h) {
        final MethodInsnNode call = (MethodInsnNode) w.m.instructions.get(j);
        return w.g.classes.names().contains(call.owner) && w.values.args(j, call.desc)
                .stream()
                .anyMatch(a -> a instanceof LambdaOf && isOf((LambdaOf) a, h));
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
