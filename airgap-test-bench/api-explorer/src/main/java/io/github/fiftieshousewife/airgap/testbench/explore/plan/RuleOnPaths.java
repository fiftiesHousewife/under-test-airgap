package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// A rule read from the bytecode put on the create's fields: its field, the field its condition tests and the field it
// must equal, each by its whole path or by its last part where no other field ends the same way. A rule whose field,
// or whose field to equal, the create doesn't send is dropped
final class RuleOnPaths {


    private RuleOnPaths() {
    }

    static Optional<Rule> of(final Rule rule, final Set<String> paths) {
        final Optional<List<String>> values = rule.is(RuleKind.SAME_AS) && !rule.getValues().isEmpty()
                ? onPath(rule.getValues().get(0), paths).map(Collections::singletonList)
                : Optional.of(rule.getValues());
        return onPath(rule.getFieldPath().getText(), paths).flatMap(path -> values.map(onPaths -> rule.toBuilder()
                .fieldPath(path)
                .clearValues()
                .values(onPaths)
                .onlyWhen(rule.getOnlyWhen() == null ? null : conditionOn(rule.getOnlyWhen(), paths))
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

    // The condition, its field on the path of the same name among those given, if one is
    private static Condition conditionOn(final Condition condition, final Set<String> paths) {
        return condition.onPath(onPath(condition.getPath(), paths).orElse(condition.getPath()));
    }

    private static String lastPart(final String path) {
        final String field = path.replace("[]", "");
        return field.substring(field.lastIndexOf('.') + 1);
    }
}
