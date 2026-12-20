package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.WrongTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

// The ways a method keeps for its callers, each reduced as it is added, as the spike of the explorer's core does: its
// conditions once, each the one instance kept of it (see Shared); none whose conditions can't all hold; none holding
// every condition of another way to the same site, as it is clear whenever that one is, and a narrower way removes
// the wider ones kept. At most 40,000 for a method, so a method many calls lead to doesn't make the summaries of
// everything above it grow without end; the method stops reading once it holds them, and is reported, as its rules
// may then be missed
final class KeptPaths {

    static final int MOST_WAYS = 40_000;

    private final Shared shared;
    private final Consumer<String> limitReached;
    private final String method;
    private final Set<PathTo> kept = new LinkedHashSet<>();
    private final Map<Site, List<Set<Condition>>> bySite = new HashMap<>();
    private boolean reported;

    KeptPaths(final Shared shared, final Consumer<String> limitReached, final String method) {
        this.shared = shared;
        this.limitReached = limitReached;
        this.method = method;
    }

    void add(final PathTo path) {
        if (isFull()) {
            return;
        }
        final PathTo once = shared.of(once(path));
        if (!Contradictions.any(once.getConditions()) && WrongTypes.isPossible(once)) {
            keep(once);
        }
    }

    private void keep(final PathTo way) {
        final Set<Condition> mine = new LinkedHashSet<>(way.getConditions());
        final List<Set<Condition>> same = bySite.computeIfAbsent(way.getSite(), ignored -> new ArrayList<>());
        if (same.stream().anyMatch(mine::containsAll)) {
            return;
        }
        same.removeIf(other -> other.containsAll(mine)
                && kept.remove(new PathTo(new ArrayList<>(other), way.getSite())));
        same.add(mine);
        kept.add(new PathTo(new ArrayList<>(mine), way.getSite()));
    }

    void addAll(final List<PathTo> paths) {
        paths.forEach(this::add);
    }

    // Whether the method holds as many ways as it keeps; the first time, it is reported
    boolean isFull() {
        if (kept.size() < MOST_WAYS) {
            return false;
        }
        report();
        return true;
    }

    List<PathTo> paths() {
        return new ArrayList<>(kept);
    }

    private void report() {
        if (!reported) {
            reported = true;
            limitReached.accept(String.format(Locale.ROOT, "%s: %d ways kept, the rest not read", method, MOST_WAYS));
        }
    }

    private static PathTo once(final PathTo path) {
        final List<Condition> conditions = new ArrayList<>(new LinkedHashSet<>(path.getConditions()));
        return conditions.size() == path.getConditions().size() ? path : new PathTo(conditions, path.getSite());
    }
}
