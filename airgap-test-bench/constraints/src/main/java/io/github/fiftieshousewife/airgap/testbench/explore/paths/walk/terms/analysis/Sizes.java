package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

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
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A term's size, counted up to {@link #MOST_NODES}, and a term cut down to a size. */
public final class Sizes {

    public static final int MOST_NODES = 150;
    private static final Set<Class<?>> LEAVES = new HashSet<>(Arrays.asList(Param.class, Const.class,
            StaticRead.class, BodyRead.class));
    private static final Map<Class<?>, Counting> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(FieldRead.class, (e, n) -> size(((FieldRead) e).getReceiver(), n));
        BY_KIND.put(CallTo.class, (e, n) -> sizes(((CallTo) e).getArguments(), size(((CallTo) e).getReceiver(), n)));
        BY_KIND.put(BodyRead.class, (e, n) -> size(((BodyRead) e).getParent(), size(((BodyRead) e).getName(), n)));
        BY_KIND.put(FirstItem.class, (e, n) -> size(((FirstItem) e).getOf(), n));
        BY_KIND.put(Operation.class, (e, n) -> size(((Operation) e).getRight(), size(((Operation) e).getLeft(), n)));
        BY_KIND.put(Merge.class, Sizes::merge);
        BY_KIND.put(Joined.class, (e, n) -> sizes(((Joined) e).getParts(), n));
        BY_KIND.put(Collected.class, (e, n) -> size(((Collected) e).getElements(), n));
        BY_KIND.put(LambdaOf.class, (e, n) -> sizes(((LambdaOf) e).getCaptured(), n));
    }

    private Sizes() {
    }

    /**
     * @param sofar the nodes counted so far
     * @return the count with the term's nodes added, stopping soon after {@link #MOST_NODES}
     */
    public static int size(final Term e, final int sofar) {
        if (e == null || sofar > MOST_NODES) {
            return sofar;
        }
        return BY_KIND.getOrDefault(e.getClass(), (ignoredTerm, n) -> n).count(e, sofar + 1);
    }

    /**
     * @param room the most nodes it may keep
     * @param depth how deep in the term the change is
     * @return the term, with each part too large to keep replaced by an unknown
     */
    public static Term pruned(final Term e, final int room, final int depth) {
        if (fits(e, room)) {
            return e;
        }
        if (room < 4 || depth > 40) {
            return new Unknown("big");
        }
        return Pruning.of(e, room, depth);
    }

    private static boolean fits(final Term e, final int room) {
        return e == null || LEAVES.contains(e.getClass()) || size(e, 0) <= room;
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
            if (n > MOST_NODES) {
                return n;
            }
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
