package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// A trial's cases file, as schema/airgap-rules-trial.schema.json gives it: the application's class folders, its
// stand-in's servers, the folders of approved rules and of each run's results, and each endpoint with the rules
// checked by hand against its source. A path in it is taken from the file's own folder
final class TrialCases {

    private final Path folder;
    private final JsonNode root;

    private TrialCases(final Path folder, final JsonNode root) {
        this.folder = folder;
        this.root = root;
    }

    static TrialCases read(final Path file) throws IOException {
        return new TrialCases(file.toAbsolutePath().getParent(), new ObjectMapper().readTree(file.toFile()));
    }

    Path file(final String key) {
        return folder.resolve(root.path(key).asText());
    }

    // The limits path reading is given, as Limits reads them: name=value, separated by spaces
    String limits() {
        final List<String> out = new ArrayList<>();
        root.path("limits").fields().forEachRemaining(e -> out.add(e.getKey() + "=" + e.getValue().asInt()));
        return String.join(" ", out);
    }

    boolean has(final String key) {
        return root.hasNonNull(key);
    }

    List<JsonNode> endpoints() {
        final List<JsonNode> out = new ArrayList<>();
        root.path("endpoints").forEach(out::add);
        return out;
    }
}
