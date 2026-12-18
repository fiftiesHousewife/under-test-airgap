package io.github.fiftieshousewife.airgap.testbench.files;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A file of one JSON object a line, as the stand-in writes its data's logs and the explorer its own.
 */
public final class JsonLines {

    private JsonLines() {
    }

    /**
     * @param file the file, or null
     * @param name the text each line holds under that name
     * @return each line's text, in order; nothing if there is no file
     * @throws IOException if it can't be read
     */
    public static List<String> texts(final File file, final String name) throws IOException {
        if (file == null || !file.isFile()) {
            return new ArrayList<>();
        }
        return Arrays.stream(TextFiles.read(file).split("\n"))
                .filter(line -> !line.trim().isEmpty())
                .map(line -> Values.text(Values.object(JsonText.parse(line), file.getName()), name, ""))
                .collect(Collectors.toList());
    }

    /**
     * @param log a log of one JSON object a line, such as explore.jsonl
     * @return the JSON objects it holds, a line each; a line that isn't one is left out, so one bad line can't end a
     *     drive; nothing if there is no file
     * @throws IOException if it can't be read
     */
    public static List<Map<?, ?>> objects(final File log) throws IOException {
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
