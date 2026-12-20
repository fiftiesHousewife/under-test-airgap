package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

// The examples an API document gives each field name across its operations, so a field one operation gives no
// example has the one the document gives a field of the same name elsewhere, the most common if it gives several. A
// nested field is known by its last part, so ratePeriods.fromDate shares fromDate's
final class DocumentExamples {

    private final Map<String, Map<String, Integer>> byName = new HashMap<>();

    // Each operation's fields: each field's name and its example, or null or empty for none
    DocumentExamples(final Collection<Map<String, String>> operations) {
        operations.forEach(fields -> fields.forEach((name, example) -> {
            if (example != null && !example.isEmpty()) {
                byName.computeIfAbsent(lastPart(name), ignored -> new TreeMap<>()).merge(example, 1, Integer::sum);
            }
        }));
    }

    Optional<String> of(final String name) {
        return Optional.ofNullable(byName.get(lastPart(name))).flatMap(examples -> examples.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry::getValue)).map(Map.Entry::getKey));
    }

    private static String lastPart(final String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    // The operation's own example for the field, else the one the document gives its name elsewhere
    String of(final Operation operation, final String name) {
        final String given = operation.fields().get(name);
        return given == null || given.isEmpty() ? of(name).orElse(null) : given;
    }
}
