package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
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
import java.util.stream.Collectors;

/** A term's size up to {@link #MOST_NODES}, with each part it repeats counted once, and a term cut to a size. */
public final class Sizes {

    public static final int MOST_NODES = 150;
    private static final Set<Class<?>> LEAVES = new HashSet<>(Arrays.asList(Param.class, Const.class,
            StaticRead.class, BodyRead.class));
    private static final Map<Class<?>, Counting> BY_KIND = new HashMap<>();
    private static final ThreadLocal<Set<Term>> PARTS_SEEN = new ThreadLocal<>();
    private static final Set<Term> EACH_REPEAT_COUNTED = new HashSet<>();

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

    /** @return the count with the term's nodes added to those counted so far, stopping soon after the most */
    public static int size(final Term e, final int sofar) {
        return PARTS_SEEN.get() != null ? counted(e, sofar) : sizeOnce(e, sofar, partsCounted());
    }

    private static int counted(final Term e, final int sofar) {
        if (e == null || sofar > MOST_NODES) {
            return sofar;
        }
        if (PARTS_SEEN.get() == EACH_REPEAT_COUNTED) {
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

    /** @return a set for the parts counted, each part counted once however many equal copies of it a term holds */
    public static Set<Term> partsCounted() {
        return new HashSet<>();
    }

    /**
     * @param counted the parts counted already in the terms measured together, each counted in full once
     * @return the count with the term's nodes added, as {@link #size(Term, int)}
     */
    public static int sizeOnce(final Term e, final int sofar, final Set<Term> counted) {
        final Set<Term> outer = PARTS_SEEN.get();
        PARTS_SEEN.set(counted);
        try {
            return counted(e, sofar);
        } finally {
            PARTS_SEEN.set(outer);
        }
    }

    /** Whether the term fits the room: counted first with each repeat again, quicker and never smaller. */
    public static boolean fits(final Term e, final int room) {
        return isLeaf(e) || sizeOnce(e, 0, EACH_REPEAT_COUNTED) <= room
                || e.sizeRepeatsOnce(t -> sizeOnce(t, 0, partsCounted())) <= room;
    }

    private static boolean isLeaf(final Term e) {
        return e == null || LEAVES.contains(e.getClass());
    }

    private static boolean isCountedAlready(final Term e) {
        final Set<Term> counted = PARTS_SEEN.get();
        return BY_KIND.containsKey(e.getClass()) && !LEAVES.contains(e.getClass()) && !counted.add(e);
    }

    // The part of the body a read is in; where the body itself came from is no part of the read's size
    private static Term bodyParent(final BodyRead b) {
        return BodyPaths.parentPath(b.getParent(), 0) == null ? null : b.getParent();
    }

    private static int sizes(final List<Term> xs, final int sofar) {
        int n = sofar;
        for (final Term x : xs) {
            n = size(x, n);
        }
        return n;
    }

    private static int merge(final Term e, final int sofar) {
        final Merge p = (Merge) e;
        int n = sizes(p.getValues(), sofar);
        if (p.getWhen() == null) {
            return n;
        }
        for (final List<Condition> conj : p.getWhen().stream().flatMap(List::stream).collect(Collectors.toList())) {
            n = conditions(conj, n);
        }
        return n;
    }

    private static int conditions(final List<Condition> conj, final int sofar) {
        int n = sofar;
        for (final Condition c : conj) {
            if (n > MOST_NODES) {
                return n;
            }
            n = size(c.getRight(), size(c.getLeft(), n));
        }
        return n;
    }

    private interface Counting {
        int count(Term e, int n);
    }
}
