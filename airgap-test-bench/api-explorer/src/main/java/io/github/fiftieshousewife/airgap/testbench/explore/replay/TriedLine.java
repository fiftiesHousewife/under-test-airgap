package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedValues;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// A try the explorer logged in explore.jsonl, found by the id it was sent with: its method, its path and the values
// it sent by each field's path
final class TriedLine {

    private static final String WITHHELD = "~withheld";
    private final String method;
    private final String path;
    private final Map<String, String> values;

    private TriedLine(final Map<?, ?> line) {
        this.method = Values.text(line, "method", "");
        this.path = Values.text(line, "path", "");
        this.values = Values.textMap(line, "values");
    }

    static TriedLine of(final File log, final String id) throws IOException {
        Map<?, ?> found = null;
        for (final String line : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
            final Map<?, ?> read = sentWith(line, id);
            found = read == null ? found : read;
        }
        if (found == null) {
            throw new IOException(String.format(Locale.ROOT, "no try in %s was sent with the id %s", log, id));
        }
        return new TriedLine(found);
    }

    private static Map<?, ?> sentWith(final String line, final String id) {
        final Object read = line.isEmpty() ? null : JsonText.parse(line);
        return read instanceof Map && id.equals(String.valueOf(((Map<?, ?>) read).get("request_id")))
                ? (Map<?, ?>) read : null;
    }

    // The values sent, a withheld one as the explore settings give it by name, each change put over
    Map<String, String> valuesWith(final Map<String, String> settings, final List<String> changes) {
        final Map<String, String> with = new LinkedHashMap<>();
        values.forEach((name, value) -> with.put(name, WITHHELD.equals(value)
                ? settings.getOrDefault(ComparedValues.lastPart(name), value) : value));
        changes.forEach(change -> changed(with, change));
        return with;
    }

    // A change is a field and its value, as x=1, or a field to leave out, as -x
    private static void changed(final Map<String, String> values, final String change) {
        final int equals = change.indexOf('=');
        if (equals > 0) {
            values.put(change.substring(0, equals), change.substring(equals + 1));
        } else if (change.startsWith("-")) {
            values.remove(change.substring(1));
        } else {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "%s is neither a field and its value, as x=1, nor a field to leave out, as -x", change));
        }
    }

    // The operation whose request with these values goes to the path the try was sent to
    Operation operationIn(final List<Operation> operations, final Map<String, String> sent)
            throws MalformedURLException {
        for (final Operation operation : operations) {
            if (operation.key().startsWith(method + " ") && path.equals(operation.sent(sent).getUrl().getPath())) {
                return operation;
            }
        }
        throw new MalformedURLException(String.format(Locale.ROOT, "no operation in the API document is %s %s", method,
                path));
    }

    static Set<String> lastParts(final Set<String> paths) {
        final Set<String> parts = new LinkedHashSet<>();
        paths.forEach(each -> parts.add(ComparedValues.lastPart(each)));
        return parts;
    }
}
