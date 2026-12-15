package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A baseline's entries are compared as JSON however the file spaces them, and an entry without a kind and a target is
// passed over; a file that isn't JSON is refused, so an update never writes over it; a run's new entries are those the
// project's baseline doesn't list.
class BaselineFileTest {

    private static final String KNOWN = "{\"kind\":\"tcp\",\"target\":\"db:5432\"}";
    private static final String NEW = "{\"kind\":\"host-lookup\",\"target\":\"api.example.com\"}";

    @Test
    void readsWritesAndFindsNewEntries(@TempDir final Path folder) throws IOException {
        final File project = folder.resolve("project.json").toFile();
        BaselineFile.write(project, Collections.singleton(KNOWN));
        final File run = Files.createDirectories(folder.resolve("run")).toFile();
        final String spaced = "{ \"baseline\" : [ {\"target\": \"db:5432\", \"kind\": \"tcp\"}, " + NEW
                + ", {\"kind\": \"tcp\"} ] }";
        Files.write(new File(run, BaselineFile.WRITTEN_BY_A_RUN).toPath(), spaced.getBytes(StandardCharsets.UTF_8));
        final File broken = Files.write(folder.resolve("broken.json"), "{".getBytes(StandardCharsets.UTF_8)).toFile();
        assertAll(
                () -> assertThat(BaselineFile.entries(project)).containsExactly(KNOWN),
                () -> assertThat(BaselineFile.newIn(run, BaselineFile.entries(project))).containsExactly(NEW),
                () -> assertThat(BaselineFile.entries(new File(run, "none.json"))).isEmpty(),
                () -> assertThatThrownBy(() -> BaselineFile.entries(broken)).isInstanceOf(IOException.class)
                        .hasMessageContaining("isn't a baseline"),
                () -> assertThat(new String(Files.readAllBytes(project.toPath()), StandardCharsets.UTF_8))
                        .isEqualTo("{\"baseline\":[\n" + KNOWN + "\n]}\n"));
    }
}
