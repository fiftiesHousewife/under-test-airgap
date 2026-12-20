package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The parameter slots a term reads, and a term kept once and shared. */
public final class Slots {

    private static final Map<Class<?>, Gathering> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(Param.class, (e, out, ignoredDepth) -> out.add(((Param) e).getSlot()));
        BY_KIND.put(Shared.class, (e, out, ignoredDepth) -> out.addAll(((Shared) e).getFree()));
        BY_KIND.put(FieldRead.class, (e, out, d) -> slots(((FieldRead) e).getReceiver(), out, d + 1));
        BY_KIND.put(CallTo.class, Slots::call);
        BY_KIND.put(Operation.class, Slots::operation);
        BY_KIND.put(Joined.class, (e, out, d) -> ((Joined) e).getParts().forEach(x -> slots(x, out, d + 1)));
        BY_KIND.put(BodyRead.class, Slots::body);
        BY_KIND.put(FirstItem.class, (e, out, d) -> slots(((FirstItem) e).getOf(), out, d + 1));
        BY_KIND.put(EachKey.class, (e, out, d) -> slots(((EachKey) e).getOf(), out, d + 1));
        BY_KIND.put(LambdaOf.class, (e, out, d) -> ((LambdaOf) e).getCaptured().forEach(x -> slots(x, out, d + 1)));
        BY_KIND.put(Collected.class, (e, out, d) -> slots(((Collected) e).getElements(), out, d + 1));
        BY_KIND.put(Merge.class, Slots::merge);
    }

    private Slots() {
    }

    /**
     * @param out the slots found so far, to which its own are added
     * @param depth how deep in the term the search is
     * @return the slots
     */
    public static Set<Integer> slots(final Term e, final Set<Integer> out, final int depth) {
        if (e == null || depth > 200) {
            return out;
        }
        out.addAll(e.slots(Slots::found));
        return out;
    }

    // A term's own slots, kept on it: found from its own top, so the same wherever it is first looked at
    private static Set<Integer> found(final Term e) {
        final Set<Integer> out = new HashSet<>();
        BY_KIND.getOrDefault(e.getClass(), (ignoredTerm, ignoredOut, ignoredDepth) -> { }).add(e, out, 0);
        return out;
    }

    /**
     * @return the term kept once and shared, unless it is already shared or unknown
     */
    public static Term ref(final Term of) {
        return of instanceof Shared || of instanceof Unknown ? of : new Shared(of, null);
    }

    private static void call(final Term e, final Set<Integer> out, final int depth) {
        slots(((CallTo) e).getReceiver(), out, depth + 1);
        ((CallTo) e).getArguments().forEach(x -> slots(x, out, depth + 1));
    }

    private static void operation(final Term e, final Set<Integer> out, final int depth) {
        slots(((Operation) e).getLeft(), out, depth + 1);
        slots(((Operation) e).getRight(), out, depth + 1);
    }

    private static void body(final Term e, final Set<Integer> out, final int depth) {
        slots(((BodyRead) e).getName(), out, depth + 1);
        slots(((BodyRead) e).getParent(), out, depth + 1);
    }

    private static void merge(final Term e, final Set<Integer> out, final int depth) {
        ((Merge) e).getValues().forEach(x -> slots(x, out, depth + 1));
        for (final Term w : Branches.whenParts((Merge) e)) {
            slots(w, out, depth + 1);
        }
    }

    private interface Gathering {
        void add(Term e, Set<Integer> out, int depth);
    }
}
