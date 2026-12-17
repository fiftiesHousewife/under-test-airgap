package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Combination;
import java.util.List;

// Rules of equal rank for one field and keyword, as one: closed sets intersected, keeping the first rule's order, and
// the first rule's set when they share no value (a conflict, see Conflicts); a lower bound the highest, an upper bound
// the lowest; values to try, and values refused, joined; any other keyword the first rule's
final class Combined {

    private Combined() {
    }

    static Rule of(final List<Rule> rules) {
        final Rule first = rules.get(0);
        return rules.size() == 1 ? first : first.kind().combined(rules).map(Combined::built).orElse(first);
    }

    private static Rule built(final Combination<Rule> combination) {
        final Rule kept = combination.getKept();
        return kept.getValues().equals(combination.getValues()) ? kept
                : kept.toBuilder().clearValues().values(combination.getValues()).build();
    }
}
