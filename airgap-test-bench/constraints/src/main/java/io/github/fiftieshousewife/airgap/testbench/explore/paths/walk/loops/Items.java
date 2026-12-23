package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;

/**
 * The item each loop holds while conditions are judged: the item of the pass the run is in, or of a pass of a loop the
 * run left while its passes are judged; a loop over a map's keys holds each key. Each list is worked out by the judge's
 * evaluation; a list it can't work out, or a pass past its last item, is undecided, given as the judge's mark for it.
 */
public final class Items implements LastPasses.Judged {

    private final LoopLists lists;
    private final Object undecided;
    private final ToIntBiFunction<Merge, Predicate<List<Condition>>> takes;
    private final Map<Each, Object> itemOf = new HashMap<>();
    private final Map<Each, Integer> positionOf = new HashMap<>();
    private Rounds in = Rounds.NONE;

    /**
     * @param lists the items a loop goes over, worked out with the items held: a list, or a map whose keys they are
     * @param takes the branch of a merge taken, judged on the ways that pass the test, as {@link #taken} gives it
     */
    public Items(final Function<Each, Object> lists, final Object undecided,
            final ToIntBiFunction<Merge, Predicate<List<Condition>>> takes) {
        this.lists = new LoopLists(lists);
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

    /** @return how many items the loop goes over */
    public Object count(final Each loop) {
        final List<?> items = lists.of(loop);
        return items == null ? undecided : items.size();
    }

    /** @return the item the loop holds now */
    public Object item(final Each e) {
        return itemOf.getOrDefault(e, undecided);
    }

    /** @return each item's position held and the passes of loops left, telling one item's values from another's */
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
        final Object item = lists.itemAt(loop, pass, null);
        return item == LoopLists.NO_ITEM ? LastPasses.UNDECIDED
                : heldFor(loop, new SimpleImmutableEntry<>(pass, item), judged::getAsInt);
    }

    @Override
    public Map<Each, Integer> held() {
        return new HashMap<>(positionOf);
    }

    // A loop over a map's keys is judged by the key it held last, at that key's place among the keys now, so a key left
    // out before it doesn't shift the passes; where the key is gone, its last pass is undecided
    @Override
    public OptionalInt lastPass(final Each loop) {
        final Optional<Object> key = in.lastHeld(loop, held());
        if (!key.isPresent()) {
            return in.lastPass(loop, held());
        }
        final List<?> now = lists.of(loop);
        return now != null && now.contains(key.get()) ? OptionalInt.of(now.indexOf(key.get())) : OptionalInt.empty();
    }

    private Object bound(final List<Map.Entry<Each, Integer>> loops, final int k, final Supplier<Object> judged) {
        if (k == loops.size()) {
            return judged.get();
        }
        final Map.Entry<Each, Integer> e = loops.get(k);
        final Object item = lists.itemAt(e.getKey(), e.getValue(), in.held().get(e.getKey()));
        return item == LoopLists.NO_ITEM ? undecided
                : heldFor(e.getKey(), new SimpleImmutableEntry<>(e.getValue(), item),
                        () -> bound(loops, k + 1, judged));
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
