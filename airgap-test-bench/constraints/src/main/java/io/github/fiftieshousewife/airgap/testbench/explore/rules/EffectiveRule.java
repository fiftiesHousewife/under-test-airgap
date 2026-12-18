package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Combination;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

// The effective rule of a field's kind, from the rules of that kind that apply to the request. Where a value can meet
// every rule the stating sources hold (bounds, which the tightest meets, or closed sets that share a value), all of
// them count, firmest first; else the rules from the firmest source do. They are combined as their kind says (see
// Kind.combination): closed sets intersected, keeping the first rule's order, and the first rule's set when they share
// no value (a conflict, see Conflicts); a lower bound the highest, an upper bound the lowest; values to try, and values
// refused, joined; any other kind the first rule's
final class EffectiveRule {

    private EffectiveRule() {
    }

    static Optional<Rule> of(final List<Rule> live) {
        final List<Rule> deciding = effectiveRules(live);
        if (deciding.isEmpty()) {
            return Optional.empty();
        }
        final Rule first = deciding.get(0);
        return Optional.of(deciding.size() == 1 ? first
                : first.behaviour().combination(deciding).map(EffectiveRule::built).orElse(first));
    }

    private static List<Rule> effectiveRules(final List<Rule> live) {
        final List<Rule> stating = live.stream()
                .filter(rule -> Conflicts.isStating(rule.getSource()))
                .sorted(Comparator.comparingInt(rule -> rule.getSource().firmness()))
                .collect(Collectors.toList());
        return stating.size() > 1 && stating.get(0).behaviour().canMeetAll(stating) ? stating : firmest(live);
    }

    // The rules from the firmest source among them
    static List<Rule> firmest(final List<Rule> live) {
        final int best = live.stream().mapToInt(rule -> rule.getSource().firmness()).min().orElse(Integer.MAX_VALUE);
        return live.stream().filter(rule -> rule.getSource().firmness() == best).collect(Collectors.toList());
    }

    private static Rule built(final Combination<Rule> combination) {
        final Rule kept = combination.getKept();
        return kept.getValues().equals(combination.getValues()) ? kept
                : kept.toBuilder().clearValues().values(combination.getValues()).build();
    }
}
