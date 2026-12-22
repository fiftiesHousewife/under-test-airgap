package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// Whether a loop's passes take the list's items one by one from the first, as the list's term holds them: the
// iterator is the list's own, made fresh, and nothing in the method takes an item from it but the loop's one next, or
// calls on the list anything that may change it, or passes it on
final class IteratorUses {

    private static final Set<String> READS = new HashSet<>(Arrays.asList(
            "iterator", "size", "isEmpty", "get", "contains", "containsAll", "indexOf", "toString", "hashCode"));
    private final Flow flow;
    private final BiFunction<Integer, Integer, Term> stack;

    IteratorUses(final Flow flow, final BiFunction<Integer, Integer, Term> stack) {
        this.flow = flow;
        this.stack = stack;
    }

    boolean takesEachInTurn(final int next, final Term iterator) {
        if (!(iterator instanceof CallTo) || !"iterator".equals(((CallTo) iterator).getName())) {
            return false;
        }
        final Term list = ((CallTo) iterator).getReceiver();
        return calls().allMatch(i -> i == next || !takesFrom(i, iterator) && !mayChange(i, list));
    }

    private IntStream calls() {
        return IntStream.range(0, flow.method().instructions.size())
                .filter(flow::isLive)
                .filter(i -> flow.method().instructions.get(i) instanceof MethodInsnNode);
    }

    private boolean takesFrom(final int i, final Term iterator) {
        return "next".equals(call(i).name) && iterator.equals(stack.apply(i, arguments(i)));
    }

    private boolean mayChange(final int i, final Term list) {
        final int args = arguments(i);
        final boolean passed = IntStream.range(0, args).anyMatch(d -> list.equals(stack.apply(i, d)));
        final boolean called = hasReceiver(i) && list.equals(stack.apply(i, args)) && !READS.contains(call(i).name);
        return passed || called;
    }

    private MethodInsnNode call(final int i) {
        return (MethodInsnNode) flow.method().instructions.get(i);
    }

    private int arguments(final int i) {
        return Type.getArgumentTypes(call(i).desc).length;
    }

    private boolean hasReceiver(final int i) {
        return call(i).getOpcode() != Opcodes.INVOKESTATIC;
    }
}
