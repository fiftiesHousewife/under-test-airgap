package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Two fields an error says each item of a list must hold together, as "a and b parameters must be present in each list
// items in c" does: each needed while the other is sent; one whose partner the create has no path for is left out
final class ItemFields {

    private static final Pattern TOGETHER = Pattern.compile("\\b([A-Za-z]\\w*+) and ([A-Za-z]\\w*+)"
            + "(?: parameters| fields| keys)?+ must (?:be present|be provided|be given|be sent|exist) in "
            + "(?:each|every|all)(?: the)?+(?: list)?+ items?+ (?:in|of) ([A-Za-z]\\w*+)");
    private final Collection<String> paths;
    private final String route;
    private final List<Rule> rules = new ArrayList<>();

    private ItemFields(final Collection<String> paths, final String route) {
        this.paths = paths;
        this.route = route;
    }

    static List<Rule> of(final String text, final Collection<String> paths, final String route) {
        final ItemFields found = new ItemFields(paths, route);
        final Matcher together = TOGETHER.matcher(Objects.toString(text, ""));
        while (together.find()) {
            found.pair(together.group(3), together.group(1), together.group(2));
            found.pair(together.group(3), together.group(2), together.group(1));
        }
        return found.rules;
    }

    private void pair(final String list, final String one, final String other) {
        final String onePath = pathOf(list, one);
        final String otherPath = pathOf(list, other);
        final Rule.RuleBuilder rule = Rule.builder().evidence(Evidence.MESSAGE).where(route);
        if (!paths.contains(onePath)) {
            return;
        }
        if (!paths.contains(otherPath)) {
            rules.add(rule.path(onePath).keyword(CreateRules.NOT_TAKEN).build());
            return;
        }
        rules.add(rule.path(otherPath).kind(Kinds.REQUIRED).when(Condition.sent(onePath)).build());
    }

    private String pathOf(final String list, final String field) {
        return paths.stream()
                .filter(path -> path.replace("[]", "").equals(list + "." + field))
                .findFirst()
                .orElse(list + "." + field);
    }
}
