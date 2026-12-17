package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Rules of equal rank for one field and keyword, as one: closed sets intersected, keeping the first rule's order, and
// the first rule's set when they share no value (a conflict, see Conflicts); a lower bound the highest, an upper bound
// the lowest; values to try, and values refused, joined; any other keyword the first rule's
final class Combined {


    private Combined() {
    }

    static Rule of(final List<Rule> rules) {
        final Rule first = rules.get(0);
        if (rules.size() == 1) {
            return first;
        }
        if ("enum".equals(first.getKeyword())) {
            return intersected(rules);
        }
        if ("examples".equals(first.getKeyword()) || "not".equals(first.getKeyword())) {
            return joined(rules);
        }
        return first.kind().combined(rules).orElse(first);
    }

    private static Rule intersected(final List<Rule> rules) {
        final List<String> common = new ArrayList<>(rules.get(0).getValues());
        rules.forEach(rule -> common.retainAll(rule.getValues()));
        return common.isEmpty() ? rules.get(0) : rules.get(0).toBuilder().clearValues().values(common).build();
    }

    private static Rule joined(final List<Rule> rules) {
        final Set<String> values = new LinkedHashSet<>();
        rules.forEach(rule -> values.addAll(rule.getValues()));
        return rules.get(0).toBuilder().clearValues().values(values).build();
    }
}
