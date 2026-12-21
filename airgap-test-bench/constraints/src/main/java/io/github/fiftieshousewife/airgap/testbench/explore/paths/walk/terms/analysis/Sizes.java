package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A term's size, with each part it repeats counted once, counted until it is past the size asked about. */
public final class Sizes {

    private static final Set<Class<?>> LEAVES = new HashSet<>(Arrays.asList(Param.class, Const.class,
            StaticRead.class, BodyRead.class));
    private static final Map<Class<?>, Counting> BY_KIND = new HashMap<>();
    private static final ThreadLocal<Count> COUNTING = new ThreadLocal<>();

    static {
        BY_KIND.put(FieldRead.class, (e, n) -> size(((FieldRead) e).getReceiver(), n));
        BY_KIND.put(CallTo.class, (e, n) -> sizes(((CallTo) e).getArguments(), size(((CallTo) e).getReceiver(), n)));
        BY_KIND.put(BodyRead.class, (e, n) -> size(bodyParent((BodyRead) e), size(((BodyRead) e).getName(), n)));
        BY_KIND.put(FirstItem.class, (e, n) -> size(((FirstItem) e).getOf(), n));
        BY_KIND.put(Operation.class, (e, n) -> size(((Operation) e).getRight(), size(((Operation) e).getLeft(), n)));
        BY_KIND.put(Merge.class, Sizes::merge);
        BY_KIND.put(Joined.class, (e, n) -> sizes(((Joined) e).getParts(), n));
        BY_KIND.put(Collected.class, (e, n) -> size(((Collected) e).getElements(), n));
        BY_KIND.put(LambdaOf.class, (e, n) -> sizes(((LambdaOf) e).getCaptured(), n));
    }

    private Sizes() {
    }

    /** @return the count with the term's nodes added to those counted so far, in full where nothing is counting */
    public static int size(final Term e, final int sofar) {
        return COUNTING.get() != null ? counted(e, sofar) : sizeOnce(e, sofar, Count.upTo(Integer.MAX_VALUE));
    }

    private static int counted(final Term e, final int sofar) {
        if (e == null || COUNTING.get().isPast(sofar)) {
            return sofar;
        }
        if (COUNTING.get().countsEachRepeat()) {
            return sofar + e.plainSize(t -> own(t, 1));
        }
        if (isCountedAlready(e)) {
            return sofar + 1;
        }
        return own(e, sofar + 1);
    }

    // The count with the parts the term holds added, the term itself counted already
    private static int own(final Term e, final int sofar) {
        return BY_KIND.getOrDefault(e.getClass(), (ignoredTerm, n) -> n).count(e, sofar);
    }

    /** @return the count with the term's nodes added, in the count of the terms measured together */
    public static int sizeOnce(final Term e, final int sofar, final Count count) {
        final Count outer = COUNTING.get();
        COUNTING.set(count);
        try {
            return counted(e, sofar);
        } finally {
            COUNTING.set(outer);
        }
    }

    /** Whether the term fits the room: counted first with each repeat again, quicker and never smaller. */
    public static boolean fits(final Term e, final int room) {
        return isLeaf(e) || sizeOnce(e, 0, Count.eachRepeatUpTo(room)) <= room
                || e.sizeRepeatsOnce(t -> sizeOnce(t, 0, Count.upTo(room))) <= room;
    }

    private static boolean isLeaf(final Term e) {
        return e == null || LEAVES.contains(e.getClass());
    }

    private static boolean isCountedAlready(final Term e) {
        return BY_KIND.containsKey(e.getClass()) && !LEAVES.contains(e.getClass())
                && COUNTING.get().isCountedAlready(e);
    }

    // The part of the body a read is in; where the body itself came from is no part of the read's size
    private static Term bodyParent(final BodyRead b) {
        return BodyPaths.parentPath(b.getParent(), 0) == null ? null : b.getParent();
    }

    private static int sizes(final List<Term> xs, final int sofar) {
        return xs.stream().reduce(sofar, (n, x) -> size(x, n), (ignoredLeft, right) -> right);
    }

    private static int merge(final Term e, final int sofar) {
        final Merge p = (Merge) e;
        final int values = sizes(p.getValues(), sofar);
        return p.getWhen() == null ? values : p.getWhen().stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .reduce(values, (n, c) -> size(c.getRight(), size(c.getLeft(), n)), (ignoredLeft, right) -> right);
    }

    private interface Counting {
        int count(Term e, int n);
    }
}
