package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;
import java.util.stream.StreamSupport;

/**
 * The item each loop over a list holds while conditions are judged: the item of the pass the run is in, or of a pass
 * of a loop the run left while its passes are judged. Each list is worked out by the judge's evaluation; a list it
 * can't work out, or a pass past its last item, is undecided, given as the judge's own mark for it.
 */
public final class Items implements LastPasses.Judged {

    private static final Object NO_ITEM = new Object();
    private final Function<Term, Object> evaluated;
    private final Object undecided;
    private final ToIntBiFunction<Merge, Predicate<List<Condition>>> takes;
    private final Map<Each, Object> itemOf = new HashMap<>();
    private final Map<Each, Integer> positionOf = new HashMap<>();
    private Rounds in = Rounds.NONE;

    /**
     * @param evaluated a term's value, worked out with the items held
     * @param takes the branch of a merge taken, judged on the ways that pass the test, as {@link #taken} gives it
     */
    public Items(final Function<Term, Object> evaluated, final Object undecided,
            final ToIntBiFunction<Merge, Predicate<List<Condition>>> takes) {
        this.evaluated = evaluated;
        this.undecided = undecided;
        this.takes = takes;
    }

    /** @return what is judged with each loop the run is in holding its item at the run's pass */
    public Object within(final Rounds rounds, final Supplier<Object> judged) {
        final Rounds outer = in;
        in = rounds;
        try {
            return bound(new ArrayList<>(rounds.active().entrySet()), 0, judged);
        } finally {
            in = outer;
        }
    }

    /** @return how many items the list has */
    public Object count(final Term list) {
        final Object items = evaluated.apply(list);
        return items instanceof Iterable ? (int) StreamSupport.stream(((Iterable<?>) items).spliterator(), false)
                .count() : undecided;
    }

    /** @return the item the loop holds now */
    public Object item(final Each e) {
        return itemOf.getOrDefault(e, undecided);
    }

    /**
     * @return the position of each item held and the passes of the loops the run left, which tell a value worked out
     *     for one item from another's; empty where none
     */
    public Map<Object, Object> positions() {
        if (positionOf.isEmpty() && in == Rounds.NONE) {
            return Collections.emptyMap();
        }
        final Map<Object, Object> out = new HashMap<>(in.key());
        out.putAll(positionOf);
        return out;
    }

    @Override
    public int taken(final Merge p, final Predicate<List<Condition>> ways) {
        return takes.applyAsInt(p, ways);
    }

    @Override
    public int heldFor(final Each loop, final int pass, final IntSupplier judged) {
        final Object item = itemAt(loop, pass);
        return item == NO_ITEM ? LastPasses.UNDECIDED
                : heldFor(loop, new SimpleImmutableEntry<>(pass, item), judged::getAsInt);
    }

    @Override
    public Map<Each, Integer> held() {
        return new HashMap<>(positionOf);
    }

    @Override
    public Rounds rounds() {
        return in;
    }

    private Object bound(final List<Map.Entry<Each, Integer>> loops, final int k, final Supplier<Object> judged) {
        if (k == loops.size()) {
            return judged.get();
        }
        final Map.Entry<Each, Integer> e = loops.get(k);
        final Object item = itemAt(e.getKey(), e.getValue());
        return item == NO_ITEM ? undecided
                : heldFor(e.getKey(), new SimpleImmutableEntry<>(e.getValue(), item),
                        () -> bound(loops, k + 1, judged));
    }

    private Object itemAt(final Each loop, final int pass) {
        final Object items = evaluated.apply(loop.getOf());
        return items instanceof Iterable ? StreamSupport.stream(((Iterable<?>) items).spliterator(), false)
                .skip(pass)
                .findFirst()
                .<Object>map(x -> x)
                .orElse(NO_ITEM) : NO_ITEM;
    }

    // What is judged while the loop holds the item at its position, the item it held before held again after
    private <T> T heldFor(final Each loop, final Map.Entry<Integer, Object> item, final Supplier<T> judged) {
        final Object before = itemOf.put(loop, item.getValue());
        final Integer at = positionOf.put(loop, item.getKey());
        try {
            return judged.get();
        } finally {
            if (at == null) {
                itemOf.remove(loop);
                positionOf.remove(loop);
            } else {
                itemOf.put(loop, before);
                positionOf.put(loop, at);
            }
        }
    }
}
