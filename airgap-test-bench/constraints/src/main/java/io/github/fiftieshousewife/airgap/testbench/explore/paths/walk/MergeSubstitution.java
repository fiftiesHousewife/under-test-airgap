package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Sizes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

// A merge with the caller's arguments in place: its conditions too while they fit, otherwise the values alone. A gated
// value or other part its conditions repeat is counted once
final class MergeSubstitution {

    private final Substitution substitution;
    private final Map<Integer, Term> actual;
    private final Set<Term> counted = Sizes.partsCounted();
    private int room;

    MergeSubstitution(final Substitution substitution, final Map<Integer, Term> actual) {
        this.substitution = substitution;
        this.actual = actual;
    }

    Term of(final Merge merge) {
        final List<Term> xs = Branches.each(merge.getValues(), x -> substitution.subst(x, actual));
        final Merge bare = new Merge(xs);
        if (merge.getWhen() == null) {
            return bare;
        }
        room = Sizes.MOST_NODES - Sizes.sizeOnce(bare, 0, counted);
        final List<List<List<Condition>>> when = new ArrayList<>();
        for (final List<List<Condition>> dnf : merge.getWhen()) {
            final List<List<Condition>> out = ways(dnf);
            if (out == null) {
                return bare;
            }
            when.add(out);
        }
        return new Merge(xs, when);
    }

    private List<List<Condition>> ways(final List<List<Condition>> dnf) {
        final List<List<Condition>> out = new ArrayList<>();
        for (final List<Condition> conj : dnf) {
            final List<Condition> cs = new ArrayList<>();
            for (final Condition c : conj) {
                final Condition d = substitution.condition(c, actual);
                room -= size(d);
                if (room < 0) {
                    return null;
                }
                cs.add(d);
            }
            out.add(cs);
        }
        return out;
    }

    private int size(final Condition d) {
        return Sizes.sizeOnce(d.getLeft(), 0, counted)
                + (d.getRight() == null ? 0 : Sizes.sizeOnce(d.getRight(), 0, counted));
    }
}
