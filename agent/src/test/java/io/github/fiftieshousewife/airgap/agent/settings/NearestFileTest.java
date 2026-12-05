package io.github.fiftieshousewife.airgap.agent.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// In a build of several modules, each module's JVM starts in its own folder and finds the build's settings file above
// it, up to the build's root, unless the module has its own.
class NearestFileTest {

    private static final Path FILE = Paths.get("testing", "airgap.yaml");

    private static Path settingsIn(final Path folder) throws IOException {
        final Path file = folder.resolve(FILE);
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        return Files.write(file, "mode: report\n".getBytes(StandardCharsets.UTF_8)).toRealPath();
    }

    @Test
    void findsTheNearestFileUpToTheRoot(@TempDir final Path build) throws IOException {
        final Path root = build.resolve("root");
        final Path module = Files.createDirectories(root.resolve("services").resolve("orders"));
        final Path own = Files.createDirectories(root.resolve("billing"));
        final Path rootFile = settingsIn(root);
        final Path ownFile = settingsIn(own);

        assertAll(
                () -> assertThat(NearestFile.of(FILE, module.toString(), root.toString()))
                        .isEqualTo(rootFile),
                () -> assertThat(NearestFile.of(FILE, own.toString(), root.toString())).isEqualTo(ownFile),
                () -> assertThat(NearestFile.of(FILE, root.toString(), root.toString()))
                        .isEqualTo(rootFile));
    }

    @Test
    void looksNoHigherThanTheRoot(@TempDir final Path build) throws IOException {
        settingsIn(build);
        final Path root = Files.createDirectories(build.resolve("root"));
        final Path module = Files.createDirectories(root.resolve("orders"));

        assertAll(
                () -> assertThat(NearestFile.of(FILE, module.toString(), root.toString())).isNull(),
                () -> assertThat(NearestFile.of(FILE, build.toString(), root.toString()))
                        .as("a folder outside the root is tried alone").isEqualTo(build.resolve(FILE).toRealPath()));
    }
}
