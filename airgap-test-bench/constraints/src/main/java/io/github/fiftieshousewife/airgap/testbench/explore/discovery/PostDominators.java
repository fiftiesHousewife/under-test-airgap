package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.BitSet;
import java.util.List;
import java.util.Set;

// Each instruction's post-dominators, by iterating to a fixed point from the method's end backwards: an instruction's
// are itself and those every one of its successors shares. An instruction with no successor ends a path. An
// instruction no path reaches has none
final class PostDominators {

    private PostDominators() {
    }

    static BitSet[] of(final List<Set<Integer>> successors, final BitSet reached) {
        final int size = successors.size();
        final BitSet[] sets = everything(size, reached);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int each = size - 1; each >= 0; each--) {
                changed |= sets[each] != null && narrowed(sets, each, successors.get(each));
            }
        }
        return sets;
    }

    private static BitSet[] everything(final int size, final BitSet reached) {
        final BitSet[] sets = new BitSet[size];
        reached.stream().filter(each -> each < size).forEach(each -> {
            sets[each] = new BitSet(size);
            sets[each].set(0, size);
        });
        return sets;
    }

    private static boolean narrowed(final BitSet[] sets, final int at, final Set<Integer> next) {
        final BitSet shared = new BitSet();
        if (!next.isEmpty()) {
            shared.set(0, sets.length);
            next.stream().filter(successor -> sets[successor] != null)
                    .forEach(successor -> shared.and(sets[successor]));
        }
        shared.set(at);
        if (shared.equals(sets[at])) {
            return false;
        }
        sets[at] = shared;
        return true;
    }
}
