package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

// The rules a person checked against the application's source, each found by its site and code, and its arguments
// where several rules share the site and code, with each property it gives: its kind, status and how it is decided
// equal, and its fields among the rule's
final class ExpectedRules {

    private static final List<String> MATCHED = Arrays.asList("site", "code", "arguments");
    private static final List<String> EQUAL = Arrays.asList("kind", "status", "decided");

    private ExpectedRules() {
    }

    static List<String> unmet(final JsonNode endpoint, final Path rules) throws IOException {
        final JsonNode file = new ObjectMapper().readTree(rules.toFile());
        final List<String> out = new ArrayList<>();
        endpoint.path("expected").forEach(e -> out.addAll(unmet(e, ruleAt(file, e))));
        return out;
    }

    private static Optional<JsonNode> ruleAt(final JsonNode file, final JsonNode expected) {
        final List<JsonNode> found = StreamSupport.stream(file.path("rules").spliterator(), false)
                .filter(r -> MATCHED.stream().allMatch(p -> !expected.has(p) || expected.path(p).equals(r.path(p))))
                .collect(Collectors.toList());
        return found.size() == 1 ? Optional.of(found.get(0)) : Optional.empty();
    }

    private static List<String> unmet(final JsonNode expected, final Optional<JsonNode> rule) {
        final String key = RuleChanges.keyOf(expected);
        final List<String> out = new ArrayList<>();
        if (!rule.isPresent()) {
            out.add(String.format(Locale.ROOT, "no one rule: %s (%s)", key, expected.path("source").asText()));
            return out;
        }
        out.addAll(unequal(key, expected, rule.get()));
        StreamSupport.stream(expected.path("fields").spliterator(), false)
                .map(JsonNode::asText)
                .filter(f -> !holds(rule.get(), f))
                .map(f -> String.format(Locale.ROOT, "%s: fields %s, expected to hold %s", key,
                        rule.get().path("fields"), f))
                .forEach(out::add);
        return out;
    }

    private static List<String> unequal(final String key, final JsonNode expected, final JsonNode rule) {
        return EQUAL.stream()
                .filter(expected::has)
                .filter(p -> !expected.path(p).equals(rule.path(p)))
                .map(p -> String.format(Locale.ROOT, "%s: %s %s, expected %s (%s)", key, p, rule.path(p),
                        expected.path(p), expected.path("source").asText()))
                .collect(Collectors.toList());
    }

    private static boolean holds(final JsonNode rule, final String field) {
        return StreamSupport.stream(rule.path("fields").spliterator(), false).anyMatch(x -> x.asText().equals(field));
    }
}
