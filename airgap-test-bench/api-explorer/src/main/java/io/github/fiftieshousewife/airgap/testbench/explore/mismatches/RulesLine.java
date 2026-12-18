package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import io.github.fiftieshousewife.airgap.testbench.files.JsonLines;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Value;

// A try's rules line in explore-sources.jsonl: its create, its request's id, and each effective rule the model held for
// each field the try sent, by the field's path
@Value
class RulesLine {

    String create;
    String requestId;
    Map<String, List<HeldRule>> fields;

    static List<RulesLine> in(final File sources) throws IOException {
        return JsonLines.objects(sources).stream()
                .filter(line -> "rules".equals(line.get("line")))
                .map(RulesLine::of)
                .collect(Collectors.toList());
    }

    boolean metEveryRule() {
        return fields.values().stream()
                .flatMap(List::stream)
                .noneMatch(HeldRule::isBroken);
    }

    private static RulesLine of(final Map<?, ?> line) {
        final Map<String, List<HeldRule>> fields = new LinkedHashMap<>();
        final Object held = line.get("fields");
        (held instanceof Map ? (Map<?, ?>) held : Collections.emptyMap())
                .forEach((path, rules) -> fields.put(String.valueOf(path), rulesIn(rules)));
        return new RulesLine(String.valueOf(line.get("create")), String.valueOf(line.get("request_id")), fields);
    }

    private static List<HeldRule> rulesIn(final Object rules) {
        return (rules instanceof List ? (List<?>) rules : Collections.emptyList()).stream()
                .filter(Map.class::isInstance)
                .map(rule -> HeldRule.of((Map<?, ?>) rule))
                .collect(Collectors.toList());
    }
}
