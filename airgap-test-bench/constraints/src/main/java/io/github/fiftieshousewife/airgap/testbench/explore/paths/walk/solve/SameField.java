package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.Value;

// An edit's effect on the other paths that read the field it changes: one it breaks, one it leaves undecided, and
// a second edit that repairs both
final class SameField {

    private final Solve s;

    SameField(final Solve s) {
        this.s = s;
    }

    Optional<PathTo> brokenOnSameField(final List<PathTo> paths, final Change change) {
        if (s.byField == null) {
            s.byField = byField(paths);
        }
        for (final String f : PathFields.changedFields(change.getBefore(), change.after())) {
            final Optional<PathTo> broken = s.byField.getOrDefault(f, Collections.emptyList())
                    .stream()
                    .filter(q -> breaks(q, f, change))
                    .findFirst();
            if (broken.isPresent()) {
                return broken;
            }
        }
        return Optional.empty();
    }

    private boolean breaks(final PathTo q, final String field, final Change change) {
        return q != change.getRepaired() && PathFields.namesField(q, field) && turns(q, change, State.FIRES);
    }

    int madeUndecided(final Change change) {
        return (int) PathFields.changedFields(change.getBefore(), change.after())
                .stream()
                .flatMap(f -> s.byField.getOrDefault(f, Collections.emptyList()).stream())
                .filter(q -> q != change.getRepaired() && turns(q, change, State.MAYBE))
                .count();
    }

    Optional<Map.Entry<String, Map<String, Object>>> withRepairOf(final List<PathTo> paths, final Change change,
            final PathTo broken) {
        return on(change.after(), () -> repairOf(paths, change, broken));
    }

    // The first second edit that clears both paths, else the first that leaves them undecided
    private Optional<Map.Entry<String, Map<String, Object>>> repairOf(final List<PathTo> paths, final Change change,
            final PathTo broken) {
        Map.Entry<String, Map<String, Object>> undecided = null;
        for (final Map.Entry<String, Map<String, Object>> second : s.edits.candidates(broken).entrySet()) {
            final State both = bothAfter(paths, new Change(change.getRepaired(), change.getBefore(), second), broken);
            final Map.Entry<String, Map<String, Object>> pair =
                    PathFields.entry(change.getEdit().getKey() + " and " + second.getKey(), second.getValue());
            if (both == State.CLEAR) {
                return Optional.of(pair);
            }
            if (undecided == null && both == State.MAYBE) {
                undecided = pair;
            }
        }
        return Optional.ofNullable(undecided);
    }

    private <T> T on(final Map<String, Object> body, final Supplier<T> judged) {
        final Map<String, Object> now = s.body;
        try {
            s.body = body;
            return judged.get();
        } finally {
            s.body = now;
        }
    }

    private Map<String, List<PathTo>> byField(final List<PathTo> paths) {
        final Map<String, List<PathTo>> out = new HashMap<>();
        for (final PathTo q : paths) {
            s.judging.state(q);
            for (final String f : s.judging.hashes.readsOf.getOrDefault(q, new ArrayList<>())) {
                out.computeIfAbsent(f.split("[.\\[]")[0], ignoredK -> new ArrayList<>()).add(q);
            }
        }
        return out;
    }

    // Whether a path is in the state given once the change is made, and clear before it
    private boolean turns(final PathTo q, final Change change, final State after) {
        return on(change.after(), () -> s.judging.state(q) == after)
                && on(change.getBefore(), () -> s.judging.state(q) == State.CLEAR);
    }

    // The repaired path and the broken one once a second edit is made as well: clear if both are, undecided if
    // neither fires and no other path on the same field breaks, else firing
    private State bothAfter(final List<PathTo> paths, final Change second, final PathTo broken) {
        return on(second.after(), () -> both(paths, second, broken));
    }

    private State both(final List<PathTo> paths, final Change second, final PathTo broken) {
        final List<State> now = Arrays.asList(s.judging.state(second.getRepaired()), s.judging.state(broken));
        if (now.contains(State.FIRES) || brokenOnSameField(paths, second).isPresent()) {
            return State.FIRES;
        }
        return now.stream().allMatch(State.CLEAR::equals) ? State.CLEAR : State.MAYBE;
    }

    // An edit tried to repair a path: the path, the body before it, and the edit with the body after it
    @Value
    static class Change {

        PathTo repaired;
        Map<String, Object> before;
        Map.Entry<String, Map<String, Object>> edit;

        Map<String, Object> after() {
            return edit.getValue();
        }
    }
}
