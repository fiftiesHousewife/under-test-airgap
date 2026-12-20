package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// When a lambda runs: one passed to an optional's orElseThrow or orElseGet just after it is made runs only when the
// optional is empty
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
