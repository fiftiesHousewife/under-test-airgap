package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A check that fails where two fields of the body differ, as a.equals(b) found false or a != b: the first must be
// sent the second's value. Keyed by the field that must match, with the field it must equal
final class Equalities {

    private static final List<String> EQUALITIES = Arrays.asList("equals", "equalsIgnoreCase");
    private static final List<String> FALSE = Arrays.asList("false", "0");

    private Equalities() {
    }

    // The rule the path's nearest check makes, if it is an equality of two fields, holding only under the nearest
    // check of another field before it, as the rule nearest a failure does
    static Optional<Rule> rule(final List<Check> path, final List<Compared> onTheBody, final String where) {
        return path.isEmpty() ? Optional.empty() : of(path.get(0)).map(pair -> Rule.builder()
                .fieldPath(pair.getKey())
                .kind(RuleKind.SAME_AS)
                .value(pair.getValue())
                .source(RuleSource.BYTECODE)
                .readAt(where)
                .build())
                .map(rule -> when(rule, onTheBody));
    }

    private static Rule when(final Rule rule, final List<Compared> onTheBody) {
        return onTheBody.stream()
                .filter(check -> !check.getPath().equals(rule.getFieldPath().getText()))
                .findFirst()
                .flatMap(NextChecks::condition)
                .map(condition -> rule.toBuilder().onlyWhen(condition).build())
                .orElse(rule);
    }

    static Optional<Map.Entry<String, String>> of(final Check check) {
        final Origin left = check.getLeft();
        if (left.getAgainst() != null && "==".equals(check.getOperator())
                && FALSE.contains(check.getRight().getConstant())) {
            return pair(withoutEquality(left), left.getAgainst());
        }
        return "!=".equals(check.getOperator()) ? pair(left, check.getRight()) : Optional.empty();
    }

    private static Optional<Map.Entry<String, String>> pair(final Origin field, final Origin other) {
        final Optional<String> path = Compared.pathOf(field);
        final Optional<String> otherPath = Compared.pathOf(other);
        return path.isPresent() && otherPath.isPresent() && !path.equals(otherPath)
                ? Optional.of(new SimpleImmutableEntry<>(path.get(), otherPath.get())) : Optional.empty();
    }

    private static Origin withoutEquality(final Origin value) {
        final List<String> calls = new ArrayList<>(value.getCalls());
        if (!calls.isEmpty() && EQUALITIES.contains(calls.get(calls.size() - 1))) {
            calls.remove(calls.size() - 1);
        }
        return value.toBuilder().calls(calls).against(null).build();
    }
}
