package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The paths a method keeps to one site's ending, whatever calls reached it: none that another covers, and two that
 * differ only in one condition holding or not merged into one without it, so a branch that doesn't decide whether
 * the site is reached doesn't double its paths.
 */
public final class SitePaths {

    private final Map<Set<Condition>, PathTo> bySet = new HashMap<>();
    private final Consumer<PathTo> kept;
    private final Consumer<PathTo> dropped;

    /** Tells the method's list of paths of each path kept and each dropped as a merge or a wider path replaces it. */
    public SitePaths(final Consumer<PathTo> kept, final Consumer<PathTo> dropped) {
        this.kept = kept;
        this.dropped = dropped;
    }

    public void add(final PathTo p) {
        final Set<Condition> mine = new HashSet<>(p.getConditions());
        if (bySet.keySet().stream().anyMatch(mine::containsAll)) {
            return;
        }
        final Optional<PathTo> merged = mergedWithTwin(p, mine);
        if (merged.isPresent()) {
            add(merged.get());
            return;
        }
        bySet.keySet()
                .stream()
                .filter(o -> o.containsAll(mine))
                .collect(Collectors.toList())
                .forEach(this::drop);
        bySet.put(mine, p);
        kept.accept(p);
    }

    private Optional<PathTo> mergedWithTwin(final PathTo p, final Set<Condition> mine) {
        for (final Condition c : p.getConditions()) {
            final Condition not = Contradictions.negated(c);
            final PathTo twin = not == null ? null : bySet.get(without(mine, c, not));
            if (twin != null) {
                drop(new HashSet<>(twin.getConditions()));
                final List<Condition> fewer = new ArrayList<>(p.getConditions());
                fewer.remove(c);
                return Optional.of(new PathTo(fewer, p.getSite()));
            }
        }
        return Optional.empty();
    }

    private static Set<Condition> without(final Set<Condition> mine, final Condition c, final Condition instead) {
        final Set<Condition> twin = new HashSet<>(mine);
        twin.remove(c);
        twin.add(instead);
        return twin;
    }

    private void drop(final Set<Condition> conditions) {
        dropped.accept(bySet.remove(conditions));
    }
}
