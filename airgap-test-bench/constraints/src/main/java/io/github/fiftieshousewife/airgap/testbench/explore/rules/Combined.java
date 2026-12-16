package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Rules of equal rank for one field and keyword, as one: closed sets intersected, keeping the first rule's order, and
// the first rule's set when they share no value, which is a conflict; a lower bound the highest, an upper bound the
// lowest; values to try joined; any other keyword the first rule's
final class Combined {

    private static final List<String> LOWER = Arrays.asList("minimum", "exclusiveMinimum", "minLength", "minItems");
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final List<String> UPPER = Arrays.asList("maximum", "exclusiveMaximum", "maxLength", "maxItems");

    private Combined() {
    }

    static Rule of(final List<Rule> rules, final List<String> conflicts) {
        final Rule first = rules.get(0);
        if (rules.size() == 1) {
            return first;
        }
        if ("enum".equals(first.getKeyword())) {
            return intersected(rules, conflicts);
        }
        if ("examples".equals(first.getKeyword())) {
            return joined(rules);
        }
        return tightest(rules, LOWER.contains(first.getKeyword()), UPPER.contains(first.getKeyword()));
    }

    private static Rule intersected(final List<Rule> rules, final List<String> conflicts) {
        final List<String> common = new ArrayList<>(rules.get(0).getValues());
        rules.forEach(rule -> common.retainAll(rule.getValues()));
        if (common.isEmpty()) {
            conflicts.add(String.format(Locale.ROOT, "%s: closed sets with no value in common, %s",
                    rules.get(0).getPath(), rules.stream().map(rule -> String.valueOf(rule.getValues()))
                            .collect(Collectors.joining(" and "))));
            return rules.get(0);
        }
        return rules.get(0).toBuilder().clearValues().values(common).build();
    }

    private static Rule joined(final List<Rule> rules) {
        final Set<String> values = new LinkedHashSet<>();
        rules.forEach(rule -> values.addAll(rule.getValues()));
        return rules.get(0).toBuilder().clearValues().values(values).build();
    }

    private static Rule tightest(final List<Rule> rules, final boolean lower, final boolean upper) {
        if (!lower && !upper || !rules.stream().allMatch(Combined::isNumber)) {
            return rules.get(0);
        }
        final Comparator<Rule> byBound = Comparator.comparing(rule -> new BigDecimal(rule.getValues().get(0)));
        final Optional<Rule> tightest = lower ? rules.stream().max(byBound) : rules.stream().min(byBound);
        return tightest.orElse(rules.get(0));
    }

    private static boolean isNumber(final Rule rule) {
        return rule.getValues().size() == 1 && NUMBER.matcher(rule.getValues().get(0)).matches();
    }
}
