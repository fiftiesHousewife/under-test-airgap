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
import java.util.function.Predicate;
import java.util.stream.Collectors;

// The value of values merged where branches join: the one whose conditions hold, or the one they agree on
final class Merges {

    private static final Predicate<Object> REACHED = v -> v != Solve.UNKNOWN && !(v instanceof Thrown);
    final LoopMembers members;
    private final Map<Merge, Boolean> loops = new IdentityHashMap<>();
    private final Solve s;

    Merges(final Solve s) {
        this.s = s;
        this.members = new LoopMembers(s, s.evaluating);
    }

    // A merge holding a value a loop carries round, as a running sum does, is undecided: it changes each round
    Object phi(final Merge p, final int d) throws Exception {
        if (p.getWhen() != null) {
            return gate(p, d);
        }
        return loops.computeIfAbsent(p, Unknown::holdsALoop) ? Solve.UNKNOWN : merged(p, d);
    }

    Object gate(final Merge p, final int d) throws Exception {
        final int taken = taken(p);
        return taken < 0 ? Solve.UNKNOWN : s.evaluating.evaluate(p.getValues().get(taken), d + 1);
    }

    // The last branch whose conditions hold; none while a later one reached under all its conditions is undecided
    private int taken(final Merge p) {
        final List<List<Condition>> undecided = new ArrayList<>();
        for (int k = p.getValues().size() - 1; k >= 0; k--) {
            final List<List<Condition>> ways = p.getWhen().get(k);
            final Object held = holds(ways);
            if (Boolean.TRUE.equals(held)) {
                return unlessReplaced(k, ways, undecided);
            }
            if (held == Solve.UNKNOWN) {
                undecided.addAll(ways);
            }
        }
        return -1;
    }

    private static int unlessReplaced(final int k, final List<List<Condition>> ways,
            final List<List<Condition>> undecided) {
        final boolean replaceable = ways.stream()
                .anyMatch(way -> undecided.stream().anyMatch(later -> later.containsAll(way)));
        return replaceable ? -1 : k;
    }

    // Whether any of the conjunctions holds: true if one does, unknown if one may, false if none can
    Object holds(final List<List<Condition>> dnf) {
        boolean unknown = false;
        for (final List<Condition> conj : dnf) {
            final Object all = members.forSomeItem(conj, this::allHold);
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
                .filter(REACHED)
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

    // No value set: the last constant set, else the first value reached, else null for a null constant, or a throw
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
