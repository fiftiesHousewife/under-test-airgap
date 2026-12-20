package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Sizes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// A merge with the caller's arguments in place: its conditions too while they fit, otherwise the values alone
final class MergeSubstitution {

    private final Substitution substitution;
    private final Map<Integer, Term> actual;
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
        room = Sizes.MOST_NODES - Sizes.size(bare, 0);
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

    private static int size(final Condition d) {
        return Sizes.size(d.getLeft(), 0) + (d.getRight() == null ? 0 : Sizes.size(d.getRight(), 0));
    }
}
