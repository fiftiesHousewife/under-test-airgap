package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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

    private final Map<Set<Condition>, Kept> bySet = new HashMap<>();
    private final Map<Condition, Set<Kept>> byCondition = new HashMap<>();
    private final Consumer<PathTo> kept;
    private final Consumer<PathTo> dropped;

    /** Tells the method's list of paths of each path kept and each dropped as a merge or a wider path replaces it. */
    public SitePaths(final Consumer<PathTo> kept, final Consumer<PathTo> dropped) {
        this.kept = kept;
        this.dropped = dropped;
    }

    public void add(final PathTo p) {
        final Set<Condition> mine = new HashSet<>(p.getConditions());
        if (isCovered(mine)) {
            return;
        }
        final Optional<PathTo> merged = mergedWithTwin(p, mine);
        if (merged.isPresent()) {
            add(merged.get());
            return;
        }
        covering(mine).forEach(this::drop);
        final Kept k = new Kept(mine, p);
        bySet.put(mine, k);
        mine.forEach(c -> byCondition.computeIfAbsent(c, ignored -> new HashSet<>()).add(k));
        kept.accept(p);
    }

    // Whether a path kept has only conditions this one has: each kept path's conditions met among this one's are
    // counted, and one met as often as it has conditions is covered
    private boolean isCovered(final Set<Condition> mine) {
        if (bySet.containsKey(Collections.<Condition>emptySet())) {
            return true;
        }
        final Map<Kept, Integer> met = new HashMap<>();
        mine.stream()
                .flatMap(c -> byCondition.getOrDefault(c, Collections.emptySet()).stream())
                .forEach(k -> met.merge(k, 1, Integer::sum));
        return met.entrySet().stream().anyMatch(e -> e.getValue() == e.getKey().conditions.size());
    }

    // Each path kept that has every condition this one has
    private List<Kept> covering(final Set<Condition> mine) {
        if (mine.isEmpty()) {
            return new ArrayList<>(bySet.values());
        }
        return mine.stream()
                .map(c -> byCondition.getOrDefault(c, Collections.emptySet()))
                .min(Comparator.comparingInt(Set::size))
                .orElse(Collections.emptySet())
                .stream()
                .filter(k -> k.conditions.containsAll(mine))
                .collect(Collectors.toList());
    }

    private Optional<PathTo> mergedWithTwin(final PathTo p, final Set<Condition> mine) {
        for (final Condition c : p.getConditions()) {
            final Condition not = Contradictions.negated(c);
            final Kept twin = not == null ? null : bySet.get(without(mine, c, not));
            if (twin != null) {
                drop(twin);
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

    private void drop(final Kept k) {
        k.conditions.forEach(c -> byCondition.get(c).remove(k));
        bySet.remove(k.conditions);
        dropped.accept(k.path);
    }

    // A path kept, indexed under each of its conditions; one entry is one path, so entries compare as objects
    private static final class Kept {
        private final Set<Condition> conditions;
        private final PathTo path;

        private Kept(final Set<Condition> conditions, final PathTo path) {
            this.conditions = conditions;
            this.path = path;
        }
    }
}
