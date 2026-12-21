package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The ways a site's check is reached: each path's conditions on other fields, which hold together, are one
// alternative, and any alternative reaches the check. An alternative holding a smaller one adds nothing, so it is
// dropped, and the same one is written once. Where a condition alone is one alternative and its opposite alone another,
// the check is reached whatever the other fields hold, so there are no triggers. Merging the alternatives that differ
// only in a condition and its opposite more widely was measured with a library's minimising and left out: on a large
// endpoint it removed 1% of the conditions for a tenth more time
final class TriggerAlternatives {

    private static final Map<String, String> OPPOSITE = new HashMap<>();

    static {
        OPPOSITE.put("==", "!=");
        OPPOSITE.put("!=", "==");
        OPPOSITE.put("<", ">=");
        OPPOSITE.put(">=", "<");
        OPPOSITE.put(">", "<=");
        OPPOSITE.put("<=", ">");
    }

    private TriggerAlternatives() {
    }

    // Each path's triggers; none where a path reaches the check under no condition, which makes every other way to it
    // needless
    static List<List<Condition>> of(final List<List<Condition>> paths) {
        final List<Set<Condition>> sets = paths.stream()
                .map(LinkedHashSet::new)
                .distinct()
                .collect(Collectors.toList());
        if (sets.isEmpty() || sets.stream().anyMatch(Set::isEmpty) || eitherWay(sets)) {
            return Collections.emptyList();
        }
        return sets.stream()
                .filter(set -> sets.stream().noneMatch(other -> holdsSmaller(set, other)))
                .map(ArrayList::new)
                .collect(Collectors.toList());
    }

    private static boolean eitherWay(final List<Set<Condition>> sets) {
        final Set<Condition> alone = sets.stream()
                .filter(set -> set.size() == 1)
                .map(set -> set.iterator().next())
                .collect(Collectors.toSet());
        return alone.stream()
                .anyMatch(c -> OPPOSITE.containsKey(c.getOperator())
                        && alone.contains(new Condition(OPPOSITE.get(c.getOperator()), c.getLeft(), c.getRight())));
    }

    private static boolean holdsSmaller(final Set<Condition> set, final Set<Condition> other) {
        return other.size() < set.size() && set.containsAll(other);
    }
}
