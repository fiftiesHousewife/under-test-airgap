package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class MismatchLogs {

    static final String CREATE = "POST /loans";

    private final List<Object> sources = new ArrayList<>();
    private final List<Object> tries = new ArrayList<>();
    private final List<Object> results = new ArrayList<>();

    static Map<String, Object> notTaken() {
        final Map<String, Object> notTaken = broken(rule("POST /loans", RuleSource.MESSAGE));
        notTaken.put("keyword", RuleKind.NOT_TAKEN.keyword());
        return notTaken;
    }

    static Map<String, Object> rule(final String where, final RuleSource evidence, final String... values) {
        final Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("keyword", "enum");
        rule.put("values", List.of(values));
        rule.put("evidence", evidence.name());
        rule.put("where", where);
        rule.put("met", true);
        return rule;
    }

    static Map<String, Object> broken(final Map<String, Object> rule) {
        final Map<String, Object> broken = new LinkedHashMap<>(rule);
        broken.put("met", false);
        return broken;
    }

    MismatchLogs tried(final String id, final int status, final Map<String, List<Map<String, Object>>> fields) {
        sources.add(Map.of("line", "rules", "create", CREATE, "request_id", id, "fields", fields));
        tries.add(Map.of("request_id", id, "status", status, "response", "{\"error\":\"" + status + "\"}",
                "values", Map.of("kind", "C")));
        return this;
    }

    MismatchLogs ended(final String ended) {
        results.add(Map.of("create", CREATE, "ended", ended, "requests", tries.size()));
        return this;
    }

    List<String> written(final Path folder) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), lines(tries), StandardCharsets.UTF_8);
        Files.write(folder.resolve(CreateResults.FILE), lines(results), StandardCharsets.UTF_8);
        Files.write(folder.resolve("explore-sources.jsonl"), lines(sources), StandardCharsets.UTF_8);
        return ValueMismatches.written(folder.resolve("explore.jsonl").toFile(),
                folder.resolve("explore-sources.jsonl").toFile());
    }

    static List<Map<String, Object>> mismatches(final Path folder) throws IOException {
        return Files.readAllLines(folder.resolve(ValueMismatches.FILE), StandardCharsets.UTF_8).stream()
                .map(line -> object(JsonText.parse(line)))
                .collect(Collectors.toList());
    }

    static Map<String, Object> object(final Object parsed) {
        final Map<String, Object> object = new LinkedHashMap<>();
        ((Map<?, ?>) parsed).forEach((key, value) -> object.put(String.valueOf(key), value));
        return object;
    }

    private static List<String> lines(final List<Object> lines) {
        return lines.stream()
                .map(JsonWriting::of)
                .collect(Collectors.toList());
    }
}
