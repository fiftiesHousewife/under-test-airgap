package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.types.TypedMessages;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.ListedValues;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.MessageLimits;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.Rejections;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

// What a failure's message shows of a field, as rules at a message's rank: a closed set it lists, as "must be one of
// [A, B]" does, or a message naming the type a field takes does (see ListedValues and TypedMessages); a bound, a
// pattern or another field it must equal, and a field taken only in another case, to leave out (see MessageLimits);
// the most
// characters it says the field takes (see Rejections); and the type it shows the field takes (see TypeRules)
final class MessageRules {

    private final List<Rule> rules = new ArrayList<>();
    private final String route;

    private MessageRules(final String route) {
        this.route = route;
    }

    static List<Rule> of(final TryOutcome read, final Map<String, String> body, final String route) {
        final MessageRules found = new MessageRules(route);
        listed(read, body).forEach((path, values) -> found.add(path, RuleKind.ENUM.keyword(), values));
        MessageLimits.takenOnlyOtherwise(read.getText(), body)
                .forEach(path -> found.add(path, RuleKind.NOT_TAKEN.keyword(), Collections.emptyList()));
        MessageLimits.of(read.getText(), body).forEach((path, limits) -> limits
                .forEach((keyword, value) -> found.add(path, keyword, Collections.singleton(value))));
        Rejections.mostCharacters(read.getText(), body)
                .forEach((path, most) -> found.add(path, RuleKind.MAX_LENGTH.keyword(),
                        Collections.singleton(String.valueOf(most))));
        found.rules.addAll(TypeRules.of(read, body, route));
        return found.rules;
    }

    private void add(final String path, final String keyword, final Collection<String> values) {
        rules.add(Rule.builder()
                .fieldPath(path)
                .keyword(keyword)
                .values(values)
                .source(RuleSource.MESSAGE)
                .readAt(route)
                .build());
    }

    private static Map<String, Set<String>> listed(final TryOutcome read, final Map<String, String> body) {
        final Map<String, Set<String>> listed = new LinkedHashMap<>(ListedValues.of(read.getText(), body));
        TypedMessages.listed(Objects.toString(read.getText(), "") + "\n" + Objects.toString(read.getThrown(), ""),
                body).forEach(listed::putIfAbsent);
        return listed;
    }
}
