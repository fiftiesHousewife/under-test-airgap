package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Each comparison the agent kept for a request, with its place's line from the table, as one line of text: its id,
// place, kind, read, values, items, relation, outcome and the method of the call that led to it
final class RecordedLines {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private RecordedLines() {
    }

    static List<String> of(final Path folder, final String id) throws IOException {
        final Path file = folder.resolve("calls-comparisons").resolve(id + ".jsonl");
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        final Map<Integer, JsonNode> places = new HashMap<>();
        final Map<Integer, JsonNode> methods = new HashMap<>();
        for (final String line : Files.readAllLines(folder.resolve("calls-comparison-places.jsonl"))) {
            final JsonNode node = JSON.readTree(line);
            if (node.has("place")) {
                places.put(node.get("place").asInt(), node);
            } else {
                methods.put(node.get("method").asInt(), node);
            }
        }
        return Files.readAllLines(file, StandardCharsets.UTF_8)
                .stream()
                .map(line -> new Table(places, methods).shown(id, JSON.readTree(line)))
                .collect(Collectors.toList());
    }

    static List<String> ofAll(final Path folder) throws IOException {
        final Path in = folder.resolve("calls-comparisons");
        if (!Files.isDirectory(in)) {
            return new ArrayList<>();
        }
        final List<String> ids;
        try (Stream<String> names = Files.list(in).map(f -> String.valueOf(f.getFileName()))) {
            ids = names.filter(name -> name.endsWith(".jsonl"))
                    .sorted()
                    .map(name -> name.substring(0, name.length() - ".jsonl".length()))
                    .collect(Collectors.toList());
        }
        final List<String> all = new ArrayList<>();
        for (final String id : ids) {
            all.addAll(of(folder, id));
        }
        return all;
    }

    private static final class Table {

        private final Map<Integer, JsonNode> places;
        private final Map<Integer, JsonNode> methods;

        Table(final Map<Integer, JsonNode> places, final Map<Integer, JsonNode> methods) {
            this.places = places;
            this.methods = methods;
        }

        String shown(final String id, final JsonNode outcome) {
            final JsonNode place = places.get(outcome.get(0).asInt());
            final StringBuilder out = new StringBuilder("{\"id\":").append(JSON.writeValueAsString(id));
            out.append(",\"at\":").append(place.get("at")).append(",\"comparison\":").append(place.get("comparison"));
            out.append(",\"kind\":").append(place.get("kind"));
            optional(out, "read", place.get("read"));
            if (outcome.size() > 4) {
                out.append(",\"values\":").append(outcome.get(4));
                optional(out, "among", outcome.get(5).isEmpty() ? null : outcome.get(5));
            }
            optional(out, "relation", place.get("relation"));
            out.append(",\"outcome\":").append(outcome.get(3));
            final JsonNode calling = methods.get(outcome.get(1).asInt());
            final Object method = calling == null ? "null" : calling.get("name");
            return out.append(",\"calledFrom\":").append(method).append('}').toString();
        }
    }

    private static void optional(final StringBuilder out, final String name, final JsonNode value) {
        if (value != null) {
            out.append(",\"").append(name).append("\":").append(value);
        }
    }
}
