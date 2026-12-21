package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

// How one rules file differs from another, rule by rule: each rule only one holds, by its key, and each
// property a rule both hold has with another value; then each disagreement only one lists
final class RuleChanges {

    private static final ObjectMapper JSON = new ObjectMapper();

    private RuleChanges() {
    }

    static List<String> between(final Path before, final Path after) throws IOException {
        final JsonNode was = JSON.readTree(before.toFile());
        final JsonNode is = JSON.readTree(after.toFile());
        final List<String> out = new ArrayList<>(changedRules(byKey(was), byKey(is)));
        out.addAll(onlyIn("disagreement gone", texts(was), texts(is)));
        out.addAll(onlyIn("disagreement new", texts(is), texts(was)));
        return out;
    }

    // A rule's site, code and arguments: a site in a method many callers share has a rule for each way it is reached
    static String keyOf(final JsonNode rule) {
        return rule.path("site").asText() + " | " + rule.path("code").asText() + " | " + rule.path("arguments");
    }

    private static List<String> changedRules(final Map<String, JsonNode> was, final Map<String, JsonNode> is) {
        final List<String> out = new ArrayList<>(onlyIn("rule gone", was.keySet(), is.keySet()));
        out.addAll(onlyIn("rule new", is.keySet(), was.keySet()));
        was.keySet()
                .stream()
                .filter(is::containsKey)
                .flatMap(k -> changedProperties(k, was.get(k), is.get(k)).stream())
                .forEach(out::add);
        return out;
    }

    private static List<String> changedProperties(final String key, final JsonNode was, final JsonNode is) {
        final TreeSet<String> names = new TreeSet<>();
        was.fieldNames().forEachRemaining(names::add);
        is.fieldNames().forEachRemaining(names::add);
        return names.stream()
                .filter(n -> !was.path(n).equals(is.path(n)))
                .map(n -> String.format(Locale.ROOT, "rule changed: %s: %s %s -> %s", key, n, was.path(n), is.path(n)))
                .collect(Collectors.toList());
    }

    private static Map<String, JsonNode> byKey(final JsonNode file) {
        final Map<String, JsonNode> out = new TreeMap<>();
        file.path("rules").forEach(r -> out.merge(keyOf(r), r, (a, ignored) -> a));
        return out;
    }

    private static TreeSet<String> texts(final JsonNode file) {
        return StreamSupport.stream(file.path("disagreements").spliterator(), false)
                .map(JsonNode::asText)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static List<String> onlyIn(final String what, final Set<String> in, final Set<String> notIn) {
        return in.stream()
                .filter(k -> !notIn.contains(k))
                .map(k -> String.format(Locale.ROOT, "%s: %s", what, k))
                .collect(Collectors.toList());
    }
}
