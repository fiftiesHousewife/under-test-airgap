package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Count;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Sizes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// A merge with the caller's arguments in place. Each value's conditions are worked out with them, and a value they
// rule out is dropped. Of a merge of values, one value left is the merge's value, as some way to it was taken. Of a
// collection's elements, each is added only under its conditions, so they are kept on one value left too, and none
// left is an empty collection. The conditions are kept on the values left while they fit, otherwise the values
// alone. A gated value or other part its conditions repeat is counted once
final class MergeSubstitution {

    private final Substitution substitution;
    private final Evaluation evaluation;
    private final Map<Integer, Term> actual;
    private final Count counted;

    MergeSubstitution(final Substitution substitution, final Evaluation evaluation, final Map<Integer, Term> actual) {
        this.substitution = substitution;
        this.evaluation = evaluation;
        this.actual = actual;
        this.counted = Count.upTo(substitution.room());
    }

    Term of(final Merge merge) {
        final List<Term> xs = Branches.each(merge.getValues(), x -> substitution.subst(x, actual));
        if (merge.getWhen() == null) {
            return new Merge(xs);
        }
        final Merge left = possible(xs, merge.getWhen());
        if (left.getValues().isEmpty()) {
            return new Merge(xs);
        }
        return left.getValues().size() == 1 ? left.getValues().get(0) : fitted(left);
    }

    Term elements(final Merge merge) {
        final List<Term> xs = Branches.each(merge.getValues(), x -> substitution.subst(x, actual));
        return merge.getWhen() == null ? new Merge(xs) : fitted(possible(xs, merge.getWhen()));
    }

    // Each value some way to which is left, with those ways
    private Merge possible(final List<Term> xs, final List<List<List<Condition>>> when) {
        final List<Integer> kept = new ArrayList<>();
        final List<List<List<Condition>>> ways = IntStream.range(0, xs.size())
                .mapToObj(k -> possible(when.get(k)))
                .collect(Collectors.toList());
        IntStream.range(0, xs.size())
                .filter(k -> !ways.get(k).isEmpty())
                .forEach(kept::add);
        return new Merge(
                kept.stream().map(xs::get).collect(Collectors.toList()),
                kept.stream().map(ways::get).collect(Collectors.toList()));
    }

    // Each way the value is taken with the caller's arguments in place, but those a condition rules out
    private List<List<Condition>> possible(final List<List<Condition>> dnf) {
        return dnf.stream()
                .map(conj -> conj.stream()
                        .map(c -> substitution.condition(c, actual))
                        .collect(Collectors.toList()))
                .filter(conj -> conj.stream().noneMatch(evaluation::isNever))
                .collect(Collectors.toList());
    }

    private Term fitted(final Merge gated) {
        if (substitution.isWhole()) {
            return gated;
        }
        final Merge bare = new Merge(gated.getValues());
        final int conditions = gated.getWhen().stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .mapToInt(this::size)
                .sum();
        if (Sizes.sizeOnce(bare, 0, counted) + conditions <= substitution.room()) {
            return gated;
        }
        substitution.tooLarge("a merge put into a caller lost its conditions");
        return bare;
    }

    private int size(final Condition d) {
        return Sizes.sizeOnce(d.getLeft(), 0, counted)
                + (d.getRight() == null ? 0 : Sizes.sizeOnce(d.getRight(), 0, counted));
    }
}
