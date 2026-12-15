package io.github.fiftieshousewife.airgap.agentapi;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * What a run was guarded with, as the agent wrote it to {@link #FILE} in the run's folder: read by each build tool's
 * plugin, which prints it after the run, so the mode in force and everything allowed are seen in every build's
 * output and not only in the settings file.
 */
public final class RunFiles {

    public static final String FILE = "calls-run.json";

    private RunFiles() {
    }

    /**
     * @param run a run's folder
     * @return what to print for it: its mode, its settings file and what it allowed; or {@code null} if the agent
     *     left no file there
     * @throws IOException if the file can't be read
     */
    public static String lineFor(final File run) throws IOException {
        final Map<?, ?> written = read(run);
        if (written == null) {
            return null;
        }
        final List<String> allowed = Values.texts(written, "allow");
        return "airgap: " + run.getName() + " ran in mode " + Values.text(written, "mode", "") + "; settings file: "
                + Values.text(written, "settings_file", "none") + "; allowed: "
                + (allowed.isEmpty() ? "nothing" : String.join(", ", allowed));
    }

    private static Map<?, ?> read(final File run) throws IOException {
        final File file = new File(run, FILE);
        if (!file.isFile()) {
            return null;
        }
        return Values.object(JsonText.parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)),
                file.getPath());
    }
}
