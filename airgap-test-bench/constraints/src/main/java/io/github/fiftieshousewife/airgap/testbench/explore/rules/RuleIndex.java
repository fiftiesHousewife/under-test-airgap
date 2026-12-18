package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The rules of one create, each kept once by its field, kind, source and condition, in the order first read, and
// found by its field and kind without reading the rest: a create of many fields reads its model for each field on
// every try, and its rules grow with each try
final class RuleIndex {

    private final Map<List<Object>, Rule> byKey = new LinkedHashMap<>();
    private final Map<FieldPath, Map<RuleKind, Set<List<Object>>>> byField = new HashMap<>();

    // The rule added, or its values joined to the rule its source read before; whether the rules changed
    boolean join(final Rule rule) {
        final List<Object> key = key(rule);
        final Rule kept = byKey.get(key);
        if (kept == null) {
            byKey.put(key, rule);
            byField.computeIfAbsent(rule.getFieldPath(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(rule.getKind(), ignored -> new LinkedHashSet<>())
                    .add(key);
            return true;
        }
        final Set<String> values = new LinkedHashSet<>(kept.getValues());
        final boolean grown = values.addAll(rule.getValues());
        byKey.put(key, kept.toBuilder().clearValues().values(values).build());
        return grown;
    }

    List<Rule> of(final FieldPath path, final RuleKind kind) {
        return byField.getOrDefault(path, Collections.emptyMap())
                .getOrDefault(kind, Collections.emptySet())
                .stream()
                .map(byKey::get)
                .collect(Collectors.toList());
    }

    // The kinds a field has rules of, in the order first read
    Set<RuleKind> kinds(final FieldPath path) {
        return byField.getOrDefault(path, Collections.emptyMap()).keySet();
    }

    Collection<Rule> all() {
        return new ArrayList<>(byKey.values());
    }

    // A rule's field, kind, source and condition: what stays the same as its values grow
    private static List<Object> key(final Rule rule) {
        return Arrays.asList(rule.getFieldPath(), rule.getKind(), rule.getSource(), rule.getOnlyWhen());
    }
}
