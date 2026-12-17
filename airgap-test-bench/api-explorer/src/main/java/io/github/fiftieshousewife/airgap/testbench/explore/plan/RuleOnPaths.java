package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// A rule read from the bytecode put on the create's fields: its field, the field its condition tests and the field it
// must equal, each by its whole path or by its last part where no other field ends the same way. A rule whose field,
// or whose field to equal, the create doesn't send is dropped
final class RuleOnPaths {

    private static final String SAME_AS = "sameAs";

    private RuleOnPaths() {
    }

    static Optional<Rule> of(final Rule rule, final Set<String> paths) {
        final Optional<List<String>> values = SAME_AS.equals(rule.getKeyword()) && !rule.getValues().isEmpty()
                ? onPath(rule.getValues().get(0), paths).map(Collections::singletonList)
                : Optional.of(rule.getValues());
        return onPath(rule.getPath(), paths).flatMap(path -> values.map(onPaths -> rule.toBuilder()
                .path(path)
                .clearValues()
                .values(onPaths)
                .when(rule.getWhen() == null ? null : new Condition(onPath(rule.getWhen().getPath(), paths)
                        .orElse(rule.getWhen().getPath()), rule.getWhen().getValues()))
                .build()));
    }

    static Optional<String> onPath(final String named, final Set<String> paths) {
        if (paths.contains(named)) {
            return Optional.of(named);
        }
        final List<String> ending = paths.stream()
                .filter(path -> lastPart(path).equals(named))
                .collect(Collectors.toList());
        return ending.size() == 1 ? Optional.of(ending.get(0)) : Optional.empty();
    }

    private static String lastPart(final String path) {
        final String field = path.replace("[]", "");
        return field.substring(field.lastIndexOf('.') + 1);
    }
}
