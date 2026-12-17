package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// What a check of a field tests: that the field is sent, left out or sent a value, read as the condition a rule on
// another field holds under (see PathRules); and a rule held whichever way such a check went, held always
final class NextChecks {

    private static final Pattern PRESENCE = Pattern.compile("^(?:has|contains)(?![a-z])|(?:[eE]xists|[pP]resent)$");

    private NextChecks() {
    }

    // The next check, where it tests a field for a value, for being sent or for being left out: a rule on another field
    // holds only then
    static Optional<Condition> condition(final Compared check) {
        if (isValueSent(check)) {
            return Optional.of(new Condition(check.getPath(), Collections.singletonList(check.getConstant())));
        }
        if (isLeftOut(check)) {
            return Optional.of(Condition.notSent(check.getPath()));
        }
        return isSent(check) ? Optional.of(Condition.sent(check.getPath())) : Optional.empty();
    }

    static boolean isPresence(final Compared check) {
        return check.getReader() != null && PRESENCE.matcher(check.getReader()).find();
    }

    // Whether the path goes on only while the field is sent: not null, or a test by its name, such as has("x"), true
    static boolean isSent(final Compared check) {
        final boolean present = "null".equals(check.getConstant()) || isPresence(check);
        return present && "!=".equals(check.getOperator()) && check.getCalls().isEmpty();
    }

    // Whether the path goes on only while the field is left out, as the first of two null checks that fail together
    static boolean isLeftOut(final Compared check) {
        final boolean present = "null".equals(check.getConstant()) || isPresence(check);
        return present && "==".equals(check.getOperator()) && check.getCalls().isEmpty();
    }

    static boolean isValueSent(final Compared check) {
        return "==".equals(check.getOperator()) && check.getCalls().isEmpty() && !isTest(check);
    }

    static boolean isTest(final Compared check) {
        return "null".equals(check.getConstant()) || "false".equals(check.getConstant());
    }

    static List<Rule> heldEitherWay(final List<Rule> rules) {
        final Map<List<Object>, List<Rule>> alike = rules.stream().collect(Collectors.groupingBy(
                rule -> Arrays.asList(rule.getPath(), rule.getKeyword(), rule.getValues()), LinkedHashMap::new,
                Collectors.toList()));
        return alike.values().stream()
                .flatMap(each -> isEitherWay(each) ? Stream.of(each.get(0).toBuilder().when(null).build())
                        : each.stream())
                .distinct()
                .collect(Collectors.toList());
    }

    // Held under no condition on one path, or both while one field is sent and while it is left out
    private static boolean isEitherWay(final List<Rule> alike) {
        return alike.size() > 1 && (alike.stream().anyMatch(rule -> rule.getWhen() == null) || alike.stream()
                .filter(rule -> rule.getWhen().isLeft())
                .anyMatch(left -> alike.stream().anyMatch(rule -> isSentOf(rule, left.getWhen().getPath()))));
    }

    private static boolean isSentOf(final Rule rule, final String path) {
        return !rule.getWhen().isLeft() && rule.getWhen().getValues().isEmpty() && rule.getWhen().getPath()
                .equals(path);
    }
}
