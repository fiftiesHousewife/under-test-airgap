package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
     * @param depth how deep in the term the change is
     * @return the term with no merge keeping the conditions of its values, within calls and field reads
     */
    public static Term withoutBranches(final Term e, final int depth) {
        if (e == null || depth > 40) {
            return e;
        }
        if (e instanceof Merge) {
            return new Merge(each(((Merge) e).getValues(), x -> withoutBranches(x, depth + 1)), null);
        }
        return e instanceof CallTo ? callWithoutBranches((CallTo) e, depth) : fieldWithoutBranches(e, depth);
    }

    /**
     * @param xs the terms to change
     * @return each term changed, in a list that can't be changed
     */
    public static List<Term> each(final List<Term> xs, final UnaryOperator<Term> f) {
        final List<Term> out = xs.stream().map(f).collect(Collectors.toList());
        return IntStream.range(0, xs.size()).allMatch(i -> out.get(i) == xs.get(i))
                ? xs
                : Collections.unmodifiableList(out);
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

    private static Term callWithoutBranches(final CallTo c, final int depth) {
        return c.toBuilder()
                .receiver(withoutBranches(c.getReceiver(), depth + 1))
                .arguments(each(c.getArguments(), x -> withoutBranches(x, depth + 1)))
                .build();
    }

    private static Term fieldWithoutBranches(final Term e, final int depth) {
        if (!(e instanceof FieldRead)) {
            return e;
        }
        final FieldRead g = (FieldRead) e;
        return new FieldRead(g.getField(), withoutBranches(g.getReceiver(), depth + 1));
    }
}
