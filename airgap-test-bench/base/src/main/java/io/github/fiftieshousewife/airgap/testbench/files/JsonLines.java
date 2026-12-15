package io.github.fiftieshousewife.airgap.testbench.files;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A file of one JSON object a line, as the stand-in writes its data's logs.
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
}
