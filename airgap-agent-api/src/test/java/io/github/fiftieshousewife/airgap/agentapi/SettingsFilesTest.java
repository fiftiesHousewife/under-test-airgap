package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// In a build of several projects, each finds the build's settings file above it, unless it has its own, and looks no
// higher than the build's root.
class SettingsFilesTest {

    private static File settingsIn(final Path folder) throws IOException {
        final Path file = Files.createDirectories(folder.resolve("testing")).resolve("airgap.yaml");
        return Files.write(file, "mode: report\n".getBytes(StandardCharsets.UTF_8)).toFile();
    }

    @Test
    void findsTheNearestFileUpToTheRootAndNoHigher(@TempDir final Path build) throws IOException {
        final Path root = Files.createDirectories(build.resolve("root"));
        final File orders = Files.createDirectories(root.resolve("services/orders")).toFile();
        final Path billing = Files.createDirectories(root.resolve("billing"));
        settingsIn(build);
        final File none = SettingsFiles.nearest(orders, root.toFile());
        final File rootFile = settingsIn(root);
        final File ownFile = settingsIn(billing);

        assertAll(
                () -> assertThat(none).as("nothing above the root counts").isNull(),
                () -> assertThat(SettingsFiles.nearest(orders, root.toFile())).isEqualTo(rootFile.getCanonicalFile()),
                () -> assertThat(SettingsFiles.nearest(billing.toFile(), root.toFile()))
                        .isEqualTo(ownFile.getCanonicalFile()),
                () -> assertThat(SettingsFiles.candidates(orders, root.toFile())).containsExactly(
                        new File(orders.getCanonicalFile(), "testing/airgap.yaml"),
                        new File(orders.getCanonicalFile().getParentFile(), "testing/airgap.yaml"),
                        new File(root.toFile().getCanonicalFile(), "testing/airgap.yaml")));
    }
}
