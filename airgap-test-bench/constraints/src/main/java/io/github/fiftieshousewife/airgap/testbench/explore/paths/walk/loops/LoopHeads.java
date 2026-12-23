package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * Finds the loops over a list's items, or a map's keys, in a method's bytecode: a branch on an iterator's
 * {@code hasNext}, one side going straight to its {@code next}, the item read there the loop's; only where each pass
 * takes the next item as the list's term holds them, the method changing neither the list nor the iterator.
 */
public final class LoopHeads {

    private static final int NEAR = 6;
    private static final String HAS_NEXT = Type.getMethodDescriptor(Type.BOOLEAN_TYPE);
    private static final String NEXT = Type.getMethodDescriptor(Type.getType(Object.class));
    private static final String ITERATOR = Type.getInternalName(Iterator.class);
    private final Flow flow;
    private final BiFunction<Integer, Integer, Condition> side;
    private final BiFunction<Integer, Integer, Term> stack;
    private final IteratorUses uses;
    private Map<Integer, List<Integer>> comingFrom;

    /**
     * @param side the condition a branch's side, by the branch's and the side's instruction, is taken under
     * @param stack the term at a depth of the stack before an instruction
     */
    public LoopHeads(final Flow flow, final BiFunction<Integer, Integer, Condition> side,
            final BiFunction<Integer, Integer, Term> stack) {
        this.flow = flow;
        this.side = side;
        this.stack = stack;
        this.uses = new IteratorUses(flow, stack);
    }

    /** @return the loop whose test is the branch, if it is a loop's over a list's items or a map's keys */
    public Optional<LoopHead> at(final int branch) {
        final OptionalInt test = before(branch);
        if (!test.isPresent()) {
            return Optional.empty();
        }
        final Term iterator = stack.apply(test.getAsInt(), 0);
        return flow.successors(branch)
                .stream()
                .map(s -> head(branch, s, iterator))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .findFirst();
    }

    private Optional<LoopHead> head(final int branch, final int into, final Term iterator) {
        final OptionalInt next = nextOn(into, iterator);
        if (!next.isPresent() || !uses.takesEachInTurn(next.getAsInt(), iterator)) {
            return Optional.empty();
        }
        final Term item = stack.apply(next.getAsInt() + 1, 0);
        return item instanceof Each ? Optional.of(new LoopHead(item, side.apply(branch, into), body(branch, into)))
                : Optional.empty();
    }

    // The hasNext call the branch tests, just before it
    private OptionalInt before(final int branch) {
        int i = branch - 1;
        while (i >= 0 && insn(i).getOpcode() < 0) {
            i--;
        }
        return i >= 0 && isCall(insn(i), "hasNext", HAS_NEXT) ? OptionalInt.of(i) : OptionalInt.empty();
    }

    // The same iterator's next call, a few instructions on with no branch between
    private OptionalInt nextOn(final int into, final Term iterator) {
        int i = into;
        for (int step = 0; step < NEAR; step++) {
            if (isCall(insn(i), "next", NEXT) && iterator.equals(stack.apply(i, 0))) {
                return OptionalInt.of(i);
            }
            final Set<Integer> on = flow.successors(i);
            if (on.size() != 1) {
                return OptionalInt.empty();
            }
            i = on.iterator().next();
        }
        return OptionalInt.empty();
    }

    // The instructions reached from the side into the loop without passing its test, that lead back to the test
    private Set<Integer> body(final int branch, final int into) {
        final Set<Integer> ahead = reached(Collections.singleton(into), branch, flow::successors);
        final Set<Integer> back = reached(predecessors(branch), branch, this::predecessors);
        ahead.retainAll(back);
        ahead.add(branch);
        final int size = flow.method().instructions.size();
        new ArrayList<>(ahead).forEach(i -> ahead.addAll(Arrays.asList(size + i, 2 * size + i)));
        return ahead;
    }

    private static Set<Integer> reached(final Collection<Integer> from, final int stop,
            final IntFunction<Collection<Integer>> next) {
        final Set<Integer> seen = new HashSet<>();
        final Deque<Integer> todo = new ArrayDeque<>(from);
        while (!todo.isEmpty()) {
            final int i = todo.pop();
            if (i != stop && seen.add(i)) {
                todo.addAll(next.apply(i));
            }
        }
        return seen;
    }

    private Collection<Integer> predecessors(final int x) {
        if (comingFrom == null) {
            comingFrom = new HashMap<>();
            IntStream.range(0, flow.method().instructions.size())
                    .filter(flow::isLive)
                    .forEach(i -> flow.successors(i)
                            .forEach(s -> comingFrom.computeIfAbsent(s, ignored -> new ArrayList<>()).add(i)));
        }
        return comingFrom.getOrDefault(x, Collections.emptyList());
    }

    private AbstractInsnNode insn(final int i) {
        return flow.method().instructions.get(i);
    }

    private static boolean isCall(final AbstractInsnNode in, final String name, final String desc) {
        return in instanceof MethodInsnNode && ITERATOR.equals(((MethodInsnNode) in).owner)
                && name.equals(((MethodInsnNode) in).name) && desc.equals(((MethodInsnNode) in).desc);
    }
}
