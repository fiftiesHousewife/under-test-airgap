package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.NumberInputs;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.types.TypedMessages;
import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// The type a failure's message shows a field takes, as rules at a message's rank: the JSON type, or the format, of
// the Java type a reader failed to read the field as (see TypedMessages); a number for a field a sentence says isn't
// a valid one (see NumberInputs). And the plain value of the type a rule holds, which the next try sends the field
final class TypeRules {


    private TypeRules() {
    }

    static List<Rule> of(final TryOutcome read, final Map<String, String> body, final String route) {
        final String text = Objects.toString(read.getText(), "");
        final List<Rule> rules = new ArrayList<>();
        NumberInputs.named(text, body.keySet())
                .forEach(path -> rules.add(about(path, route).kind(RuleKind.TYPE).value("number").build()));
        TypedMessages.types(text + "\n" + Objects.toString(read.getThrown(), ""), body)
                .forEach((path, java) -> typeOf(java)
                        .ifPresent(type -> rules.add(about(path, route).keyword(type.getKeyword())
                                .values(type.getValues())
                                .build())));
        return rules;
    }

    // The plain value of the type the model holds for each field this try's message typed, from the firmest source;
    // the message's own where that source's type has none, as text, the JSON a reader of a number still takes, does
    static Map<String, String> typed(final List<Rule> messages, final CreateRequestRules model,
            final Map<String, String> body) {
        final Map<String, String> typed = new LinkedHashMap<>();
        final RequestValues chosen = RequestValues.of(body);
        messages.stream()
                .filter(TypeRules::isAboutType)
                .forEach(rule -> {
                    final Optional<String> firmest = model.effectiveRule(rule.getFieldPath(),
                            rule.getKind(), chosen)
                            .flatMap(TypeRules::plainOf);
                    (firmest.isPresent() ? firmest : plainOf(rule))
                            .ifPresent(plain -> typed.putIfAbsent(rule.getFieldPath().getText(), plain));
                });
        return typed;
    }

    static boolean isAboutType(final Rule rule) {
        return rule.is(RuleKind.TYPE) || rule.is(RuleKind.FORMAT);
    }

    // The value a field of the rule's type is sent with no example: a format's own, else a number's or a boolean's
    static Optional<String> plainOf(final Rule rule) {
        if (rule.getValues().isEmpty()) {
            return Optional.empty();
        }
        final String value = rule.getValues().get(0);
        if (rule.is(RuleKind.FORMAT)) {
            return JavaTypes.plainOf(value);
        }
        return "boolean".equals(value) ? Optional.of("true") : Optional.of(NumberInputs.PLAIN)
                .filter(ignored -> "integer".equals(value) || "number".equals(value));
    }

    private static Optional<Rule> typeOf(final String java) {
        final Optional<String> json = JavaTypes.jsonOf(java);
        if (json.isPresent()) {
            return Optional.of(about("", "").kind(RuleKind.TYPE).value(json.get()).build());
        }
        return JavaTypes.formatOf(java, false).map(format -> about("", "").kind(RuleKind.FORMAT).value(format).build());
    }

    private static Rule.RuleBuilder about(final String path, final String route) {
        return Rule.builder()
                .fieldPath(path)
                .source(RuleSource.MESSAGE)
                .readAt(route);
    }
}
