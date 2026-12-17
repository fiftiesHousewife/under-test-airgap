package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The JSON objects a log holds, a line each; a line that isn't one is left out, so one bad line can't end a drive
final class JsonLines {

    private JsonLines() {
    }

    static List<Map<?, ?>> in(final File log) throws IOException {
        final List<Map<?, ?>> lines = new ArrayList<>();
        if (log.exists()) {
            for (final String text : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
                parsed(text).ifPresent(lines::add);
            }
        }
        return lines;
    }

    private static Optional<Map<?, ?>> parsed(final String text) {
        try {
            final Object line = JsonText.parse(text);
            return line instanceof Map ? Optional.of((Map<?, ?>) line) : Optional.empty();
        } catch (final IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }
}
