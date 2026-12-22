package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// What the conditions of one way to a value read, but what a merge in them reads, judged when the merge is: the loops'
// items, and whether it passes a loop's test, which every way into the loop or on past it does
final class WayTerms {

    private WayTerms() {
    }

    static Stream<Each> items(final List<Condition> way) {
        return terms(way).stream()
                .filter(Each::isItem)
                .map(Each.class::cast);
    }

    static boolean reads(final List<Condition> way, final Each loop) {
        return items(way).anyMatch(loop::equals);
    }

    // Whether the way passes the test of the loop, or of one inside it: a condition on an iterator made from its
    // list, or from a list that reads its item
    static boolean passesTest(final List<Condition> way, final Each loop) {
        return terms(way).stream()
                .filter(t -> t instanceof CallTo && "iterator".equals(((CallTo) t).getName()))
                .map(t -> ((CallTo) t).getReceiver())
                .anyMatch(list -> loop.getOf().equals(list) || Terms.within(list).anyMatch(loop::equals));
    }

    private static List<Term> terms(final List<Condition> way) {
        final List<Term> out = new ArrayList<>();
        final Set<Term> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        final Deque<Term> todo = way.stream()
                .flatMap(c -> Stream.of(c.getLeft(), c.getRight()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayDeque::new));
        while (!todo.isEmpty()) {
            final Term t = todo.pop();
            if (!(t instanceof Merge) && seen.add(t)) {
                out.add(t);
                Terms.parts(t).stream().filter(Objects::nonNull).forEach(todo::push);
            }
        }
        return out;
    }
}
