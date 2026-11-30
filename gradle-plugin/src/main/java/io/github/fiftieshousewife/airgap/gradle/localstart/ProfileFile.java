package io.github.fiftieshousewife.airgap.gradle.localstart;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;

// The local profile the loop writes before each start, application-local.properties, in a folder the start is told
// to read settings from: each stand-in setting, sorted, below a comment naming the system it stands in for. It is
// under the build's own folder, so the agent reads it as something the build made, and the checkout stays clean.
final class ProfileFile {

    private ProfileFile() {
    }

    static void write(final File file, final Map<String, StandIn> settings) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        final StringBuilder text = new StringBuilder(
                "# Written by the airgap local-start loop: each setting stands in for a system the application"
                        + " reached.\n");
        for (final Map.Entry<String, StandIn> setting : new TreeMap<>(settings).entrySet()) {
            text.append("# ").append(setting.getValue().getWhy()).append('\n')
                    .append(setting.getKey()).append('=').append(setting.getValue().getValue()).append('\n');
        }
        Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
    }
}
