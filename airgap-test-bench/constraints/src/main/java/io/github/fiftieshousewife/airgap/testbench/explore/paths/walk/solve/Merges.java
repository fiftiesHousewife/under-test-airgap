package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// The value of values merged where branches join: the one whose conditions hold, or the one they agree on
final class Merges {

    private final Map<Merge, Boolean> loops = new IdentityHashMap<>();
    private final Solve s;

    Merges(final Solve s) {
        this.s = s;
    }

    // A merge whose branch holds the value a loop carries round, as a running sum's does, is undecided: its value
    // before the loop is not its value after it
    Object phi(final Merge p, final int d) throws Exception {
        if (p.getWhen() != null) {
            return gate(p, d);
        }
        return loops.computeIfAbsent(p, Unknown::holdsALoop) ? Solve.UNKNOWN : merged(p, d);
    }

    // The value of the branch whose conditions hold: a gate's branches are ways into one join, so one that holds
    // decides it, whatever the others' conditions are
    Object gate(final Merge p, final int d) throws Exception {
        final int taken = taken(p);
        return taken < 0 ? Solve.UNKNOWN : s.evaluating.evaluate(p.getValues().get(taken), d + 1);
    }

    // The last branch whose conditions hold, or none. A value set before the branches is reached on a way with no
    // conditions, which rules no later branch out: while a later one may replace it, no branch is taken
    private int taken(final Merge p) {
        boolean laterUndecided = false;
        for (int k = p.getValues().size() - 1; k >= 0; k--) {
            final Object held = holds(p.getWhen().get(k));
            if (Boolean.TRUE.equals(held)) {
                return takenUnless(laterUndecided, p.getWhen().get(k), k);
            }
            laterUndecided |= held == Solve.UNKNOWN;
        }
        return -1;
    }

    private static int takenUnless(final boolean laterUndecided, final List<List<Condition>> ways, final int k) {
        return laterUndecided && ways.stream().anyMatch(List::isEmpty) ? -1 : k;
    }

    // Whether any of the conjunctions holds: true if one does, unknown if one may, false if none can
    Object holds(final List<List<Condition>> dnf) {
        boolean unknown = false;
        for (final List<Condition> conj : dnf) {
            final Object all = allHold(conj);
            if (Boolean.TRUE.equals(all)) {
                return Boolean.TRUE;
            }
            unknown |= all == Solve.UNKNOWN;
        }
        return unknown ? Solve.UNKNOWN : Boolean.FALSE;
    }

    // The value branches joined without their conditions give: the one value set they agree on. A branch that
    // throws never reaches the join, so it is left out, and the merge throws only if every branch does
    Object merged(final Merge p, final int d) throws Exception {
        final List<Object> values = new ArrayList<>();
        for (final Term x : nonConstants(p)) {
            values.add(s.evaluating.evaluate(x, d + 1));
        }
        final List<Object> reached = values.stream()
                .filter(Merges::isReached)
                .collect(Collectors.toList());
        final List<Object> set = setValues(reached);
        if (!set.isEmpty()) {
            return set.size() == 1 ? set.get(0) : Solve.UNKNOWN;
        }
        if (values.stream().anyMatch(v -> v == Solve.UNKNOWN)) {
            return Solve.UNKNOWN;
        }
        return unset(p, reached, values.stream()
                .filter(Thrown.class::isInstance)
                .findFirst()
                .orElse(null));
    }

    private Object allHold(final List<Condition> conj) {
        boolean undecided = false;
        for (final Condition c : conj) {
            final Object v = s.evaluating.eval(c);
            if (Boolean.FALSE.equals(v)) {
                return Boolean.FALSE;
            }
            undecided |= v == Solve.UNKNOWN;
        }
        return undecided ? Solve.UNKNOWN : Boolean.TRUE;
    }

    private static List<Term> nonConstants(final Merge p) {
        return p.getValues()
                .stream()
                .filter(x -> !(x instanceof Const))
                .collect(Collectors.toList());
    }

    private static boolean isReached(final Object v) {
        return v != Solve.UNKNOWN && !(v instanceof Thrown);
    }

    // The values set, other than false, each once
    private static List<Object> setValues(final List<Object> reached) {
        final List<Object> values = new ArrayList<>();
        for (final Object v : reached) {
            if (v != null && !Boolean.FALSE.equals(v) && values.stream().noneMatch(w -> Comparing.sameValue(w, v))) {
                values.add(v);
            }
        }
        return values;
    }

    // Where no branch gives a value set: the last constant set, else the first value a branch reached, else null
    // where a constant branch is null, else what the branches threw
    private static Object unset(final Merge p, final List<Object> reached, final Object thrown) {
        final Object lastSet = p.getValues()
                .stream()
                .filter(Const.class::isInstance)
                .map(x -> ((Const) x).getValue())
                .filter(Objects::nonNull)
                .reduce((ignoredFirst, second) -> second)
                .orElse(null);
        if (lastSet != null) {
            return lastSet;
        }
        if (!reached.isEmpty()) {
            return reached.get(0);
        }
        return p.getValues().stream().noneMatch(Const.class::isInstance) ? thrown : null;
    }
}
