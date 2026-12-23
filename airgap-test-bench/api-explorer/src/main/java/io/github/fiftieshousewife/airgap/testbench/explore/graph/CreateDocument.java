package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Examples;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.IOException;
import java.net.URL;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// A create in the API document the loop saved: its operation, the shortest whose method is the one given and whose
// address ends as given; the document's path it is at; and the body its example gives, with the values given put in
// it or in the path
final class CreateDocument {

    private final String text;
    private final Operation found;

    private CreateDocument(final String text, final Operation found) {
        this.text = text;
        this.found = found;
    }

    static CreateDocument of(final String text, final URL base, final String route) throws IOException {
        final String[] parts = route.split(" ", 2);
        final List<Operation> operations = ApiDocument.operations(text, base);
        return new CreateDocument(text, operations.stream()
                .filter(o -> o.key().startsWith(parts[0] + " ") && o.key().endsWith(parts[1]))
                .min(Comparator.comparingInt(o -> o.key().length()))
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT, "the API document has no %s", route))));
    }

    // The document's creates, by their operations' keys (see CreatesByDepth#isCreate)
    static List<String> creates(final String text, final URL base) throws IOException {
        return ApiDocument.operations(text, base)
                .stream()
                .filter(CreatesByDepth::isCreate)
                .map(Operation::key)
                .collect(Collectors.toList());
    }

    Operation operation() {
        return found;
    }

    // The document's path the operation is at, the longest its address ends with
    String path() throws IOException {
        final String address = found.getUrl().getPath().replace("%7B", "{").replace("%7D", "}");
        return paths().keySet()
                .stream()
                .map(String::valueOf)
                .filter(address::endsWith)
                .max(Comparator.comparingInt(String::length))
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT, "no path of the document is %s",
                        address)));
    }

    // The body: the example, with each value given that isn't the path's
    Map<String, Object> example(final Map<String, Object> given) throws IOException {
        final Map<String, Object> body = new LinkedHashMap<>(Examples.example(
                JsonText.parseKeepingWholeNumbers(text), path()));
        given.entrySet()
                .stream()
                .filter(e -> !found.isInPath(e.getKey()))
                .forEach(e -> body.put(e.getKey(), e.getValue()));
        body.values().removeIf(Objects::isNull);
        return body;
    }

    // The fields at the top of the body the document declares a list or an object, each with "array" or "object"
    Map<String, String> shapes() throws IOException {
        return Examples.shapes(JsonText.parseKeepingWholeNumbers(text), path());
    }

    // The values given that the operation's path holds, as text
    Map<String, String> pathValues(final Map<String, Object> given) {
        return given.entrySet()
                .stream()
                .filter(e -> found.isInPath(e.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, e -> String.valueOf(e.getValue())));
    }

    private Map<?, ?> paths() {
        final Object paths = ((Map<?, ?>) JsonText.parse(text)).get("paths");
        return paths instanceof Map ? (Map<?, ?>) paths : new LinkedHashMap<>();
    }
}
