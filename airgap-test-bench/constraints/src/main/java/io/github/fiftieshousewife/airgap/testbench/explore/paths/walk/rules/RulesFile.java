package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Value;

/** An endpoint's rules written as JSON, as schema/airgap-explorer-rules.schema.json describes them. */
public final class RulesFile {

    private RulesFile() {
    }

    /**
     * @param file where to write it
     * @param endpoint the method handling the endpoint, as its class and name
     * @throws IOException if the file can't be written
     */
    public static void write(final Path file, final String endpoint, final Found found) throws IOException {
        final Map<String, Object> document = new LinkedHashMap<>();
        document.put("endpoint", endpoint);
        document.put("rules", found.getRules()
                .stream()
                .map(RulesFile::json)
                .collect(Collectors.toList()));
        document.put("disagreements", found.getDisagreements());
        document.put("bounds", found.getBounds());
        Files.write(file, JsonWriting.of(document).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * An endpoint's rules, where the entities' annotations and the database's catalog differ on them, and each bound
     * path reading reached, which left out of the rules what lay beyond it.
     */
    @Value
    public static class Found {
        List<Rule> rules;
        List<String> disagreements;
        List<String> bounds;
    }

    // The kind as people say it: not on the body, conditionally required
    static String kindOf(final Category kind) {
        return kind == Category.NOT_ON_BODY
                ? "not on the body"
                : kind.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    static Map<String, Object> json(final Rule rule) {
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("site", rule.getSite());
        out.put("code", rule.getCode());
        out.put("arguments", rule.getArguments());
        out.put("status", rule.getStatus());
        out.put("kind", kindOf(rule.getKind()));
        out.put("fields", rule.getFields());
        out.put("triggers", rule.getTriggers());
        out.put("cases", rule.getCases());
        out.put("decided", rule.getDecided().written());
        if (rule.getWhy() != null) {
            out.put("why", rule.getWhy());
        }
        return out;
    }
}
