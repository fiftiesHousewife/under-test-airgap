package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// What each loop goes over, as the judge's evaluation works it out: a list's items, or a map's keys
final class LoopLists {

    static final Object NO_ITEM = new Object();
    private final Function<Each, Object> lists;

    LoopLists(final Function<Each, Object> lists) {
        this.lists = lists;
    }

    // The items in order, null where they aren't worked out
    List<?> of(final Each loop) {
        final Object items = lists.apply(loop);
        final Object listed = items instanceof Map ? ((Map<?, ?>) items).keySet() : items;
        if (!(listed instanceof Iterable)) {
            return null;
        }
        final List<Object> out = new ArrayList<>();
        ((Iterable<?>) listed).forEach(out::add);
        return out;
    }

    // The item at the pass; or, where the pass held a key, that key while the map has it: a pass over a key the body
    // no longer sends doesn't happen. NO_ITEM where there is none
    Object itemAt(final Each loop, final int pass, final Object held) {
        final List<?> items = of(loop);
        if (items == null) {
            return NO_ITEM;
        }
        return held != null ? keyIn(items, held) : itemIn(items, pass);
    }

    private static Object keyIn(final List<?> items, final Object held) {
        return items.contains(held) ? held : NO_ITEM;
    }

    private static Object itemIn(final List<?> items, final int pass) {
        return pass >= 0 && pass < items.size() ? items.get(pass) : NO_ITEM;
    }
}
