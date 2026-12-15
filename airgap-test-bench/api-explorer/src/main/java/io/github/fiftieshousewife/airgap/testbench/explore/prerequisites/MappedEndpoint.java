package io.github.fiftieshousewife.airgap.testbench.explore.prerequisites;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// One endpoint as the endpoint-to-SQL mapping holds it, by its method and path with braces
final class MappedEndpoint {

    private final String endpoint;
    private final Map<?, ?> json;

    MappedEndpoint(final String key, final Map<?, ?> json) {
        this.endpoint = key;
        this.json = json;
    }

    String key() {
        return endpoint;
    }

    boolean isCreate() {
        return endpoint.startsWith("POST ");
    }

    // The path a create sends to, the part after its method
    String path() {
        return endpoint.substring(endpoint.indexOf(' ') + 1);
    }

    boolean succeeded() {
        return Values.map(json, "responses").keySet().stream().anyMatch(status -> String.valueOf(status)
                .startsWith("2"));
    }

    List<String> writes() {
        return Values.texts(json, "writes");
    }

    // Each table a lookup found no row in, with the fields whose values reached it; a lookup no field reached, as one
    // run on every request is, is left out
    Map<String, Set<String>> emptyLookups() {
        final Map<String, Set<String>> tables = new TreeMap<>();
        for (final Object each : Values.list(json, "found_no_row")) {
            final List<String> fields = Values.texts((Map<?, ?>) each, "parameters");
            if (!fields.isEmpty()) {
                tables.computeIfAbsent(Values.text((Map<?, ?>) each, "table", ""), ignoredTable -> new TreeSet<>())
                        .addAll(fields);
            }
        }
        return tables;
    }

    // Each table a path parameter's value was looked up in, by the parameter
    Map<String, Set<String>> pathLookups() {
        final Map<String, Set<String>> tables = new TreeMap<>();
        Values.map(json, "parameters").forEach((field, columns) -> {
            if (path().contains("{" + field + "}")) {
                ((List<?>) columns).stream()
                        .map(column -> Values.text((Map<?, ?>) column, "column", ""))
                        .forEach(name -> tables.computeIfAbsent(String.valueOf(field), ignoredNamed -> new TreeSet<>())
                                .add(name.substring(0, Math.max(0, name.lastIndexOf('.')))));
            }
        });
        return tables;
    }
}
