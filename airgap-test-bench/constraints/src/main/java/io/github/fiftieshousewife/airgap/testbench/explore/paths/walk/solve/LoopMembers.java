package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

// The elements a loop collected, each the value of the branch it was reached by, for each key of the body where the
// loop runs over them; and the item a loop over a list holds, one at a time, while conditions on it are judged
final class LoopMembers {

    private static final Object NOT_REACHED = new Object();
    private final Solve s;
    private final Evaluating evaluating;
    private final Map<Each, Object> itemOf = new HashMap<>();
    private final Map<Each, Integer> positionOf = new HashMap<>();

    LoopMembers(final Solve s, final Evaluating evaluating) {
        this.s = s;
        this.evaluating = evaluating;
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    Object members(final Collected c, final int d) throws Exception {
        if (!isGated(c.getElements())) {
            return Solve.UNKNOWN;
        }
        final Merge p = (Merge) c.getElements();
        final String outer = s.key;
        final List<String> keys = keysOf(p, outer);
        final List<Object> out = new ArrayList<>();
        try {
            for (final String k : keys) {
                s.key = k;
                if (!collect(p, d, out)) {
                    return Solve.UNKNOWN;
                }
            }
        } finally {
            s.key = outer;
        }
        return out;
    }

    // Each key of the body where the loop runs over them and no key is held already, else the key held
    private List<String> keysOf(final Merge p, final String outer) {
        return outer == null && p.text().contains("eachKey") ? new ArrayList<>(s.body.keySet())
                : Collections.singletonList(outer);
    }

    // Adds the value of each branch the loop's element was reached by, or is false if a branch is undecided
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    private boolean collect(final Merge p, final int d, final List<Object> out) throws Exception {
        for (int j = 0; j < p.getValues().size(); j++) {
            final Object v = reachedValue(p, j, d);
            if (v == Solve.UNKNOWN) {
                return false;
            }
            if (v != NOT_REACHED) {
                out.add(v);
            }
        }
        return true;
    }

    // The value of a branch the element was reached by, not reached where its conditions do not hold
    private Object reachedValue(final Merge p, final int j, final int d) throws Exception {
        final Object reached = s.merges.holds(p.getWhen().get(j));
        if (!Boolean.TRUE.equals(reached)) {
            return reached == Solve.UNKNOWN ? Solve.UNKNOWN : NOT_REACHED;
        }
        return evaluating.evaluate(p.getValues().get(j), d + 1);
    }

    // Where each list a loop is judged on stands, by its item's position: part of the key a value is remembered by,
    // so a value worked out for one item is never taken for another's, nor for none
    Map<Each, Integer> positions() {
        return positionOf.isEmpty() ? Collections.emptyMap() : new HashMap<>(positionOf);
    }

    // The item the loop over the list holds now, unknown where none is held
    Object item(final Each e) {
        return itemOf.getOrDefault(e, Solve.UNKNOWN);
    }

    // Whether the conditions hold for some item of each list a loop in them takes items from, one item at a time: a
    // place in a loop is reached where it is reached for any item
    Object forSomeItem(final List<Condition> conj, final Function<List<Condition>, Object> holds) {
        final Optional<Each> loop = conj.stream()
                .flatMap(c -> Stream.of(c.getLeft(), c.getRight()))
                .flatMap(Terms::within)
                .filter(Each::isItem)
                .map(Each.class::cast)
                .filter(e -> !itemOf.containsKey(e))
                .findFirst();
        return loop.isPresent() ? forEachItem(loop.get(), conj, holds) : holds.apply(conj);
    }

    private Object forEachItem(final Each loop, final List<Condition> conj,
            final Function<List<Condition>, Object> holds) {
        final Object items = evaluating.eval(loop.getOf());
        if (!(items instanceof Iterable)) {
            return Solve.UNKNOWN;
        }
        boolean unknown = false;
        int at = 0;
        for (final Object item : (Iterable<?>) items) {
            final Object held = heldFor(loop, new SimpleImmutableEntry<>(at++, item), () -> forSomeItem(conj, holds));
            if (Boolean.TRUE.equals(held)) {
                return Boolean.TRUE;
            }
            unknown |= held == Solve.UNKNOWN;
        }
        return unknown ? Solve.UNKNOWN : Boolean.FALSE;
    }

    // The conditions judged while the loop holds the item at its position, and no longer
    private Object heldFor(final Each loop, final Map.Entry<Integer, Object> item, final Supplier<Object> judged) {
        itemOf.put(loop, item.getValue());
        positionOf.put(loop, item.getKey());
        try {
            return judged.get();
        } finally {
            itemOf.remove(loop);
            positionOf.remove(loop);
        }
    }

    private static boolean isGated(final Term elements) {
        return elements instanceof Merge && ((Merge) elements).getWhen() != null;
    }
}
