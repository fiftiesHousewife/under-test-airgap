package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A merge's branches: the conditions under which each of its values is the one taken, and terms made anew. */
public final class Branches {

    private Branches() {
    }

    /**
     * @return each side of each condition its values are taken under, in order
     */
    public static List<Term> whenParts(final Merge p) {
        if (p.getWhen() == null) {
            return Collections.emptyList();
        }
        return p.getWhen().stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .flatMap(c -> c.getRight() == null ? Stream.of(c.getLeft()) : Stream.of(c.getLeft(), c.getRight()))
                .collect(Collectors.toList());
    }

    /**
     * @param kept whether a merge keeps its conditions, as a small one may while the large ones around it lose theirs
     * @param depth how deep in the term the change is
     * @return the term with no other merge keeping the conditions of its values, within calls and field reads
     */
    public static Term withoutBranches(final Term e, final Predicate<Merge> kept, final int depth) {
        if (e == null || depth > 40) {
            return e;
        }
        if (e instanceof Merge) {
            return mergeWithoutBranches((Merge) e, kept, depth);
        }
        return e instanceof CallTo ? callWithoutBranches((CallTo) e, kept, depth)
                : fieldWithoutBranches(e, kept, depth);
    }

    /**
     * @param xs the terms to change
     * @return each term changed, in a list that can't be changed
     */
    public static List<Term> each(final List<Term> xs, final UnaryOperator<Term> f) {
        for (int i = 0; i < xs.size(); i++) {
            final Term changed = f.apply(xs.get(i));
            if (changed != xs.get(i)) {
                final List<Term> out = new ArrayList<>(xs.subList(0, i));
                out.add(changed);
                xs.subList(i + 1, xs.size()).forEach(x -> out.add(f.apply(x)));
                return Collections.unmodifiableList(out);
            }
        }
        return xs;
    }

    /**
     * @param when the conditions of a merge's values: for each value, alternatives of conditions that all hold
     * @return each condition changed
     */
    public static List<List<List<Condition>>> whenEach(final List<List<List<Condition>>> when,
            final UnaryOperator<Condition> f) {
        return when.stream()
                .map(dnf -> dnf.stream()
                        .map(conj -> conj.stream().map(f).collect(Collectors.toList()))
                        .collect(Collectors.toList()))
                .collect(Collectors.toList());
    }

    private static Term mergeWithoutBranches(final Merge m, final Predicate<Merge> kept, final int depth) {
        return kept.test(m) ? m : new Merge(each(m.getValues(), x -> withoutBranches(x, kept, depth + 1)), null);
    }

    private static Term callWithoutBranches(final CallTo c, final Predicate<Merge> kept, final int depth) {
        return c.toBuilder()
                .receiver(withoutBranches(c.getReceiver(), kept, depth + 1))
                .arguments(each(c.getArguments(), x -> withoutBranches(x, kept, depth + 1)))
                .build();
    }

    private static Term fieldWithoutBranches(final Term e, final Predicate<Merge> kept, final int depth) {
        if (!(e instanceof FieldRead)) {
            return e;
        }
        final FieldRead g = (FieldRead) e;
        return new FieldRead(g.getField(), withoutBranches(g.getReceiver(), kept, depth + 1));
    }
}
