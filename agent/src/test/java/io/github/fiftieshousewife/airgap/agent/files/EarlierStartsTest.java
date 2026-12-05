package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Settings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Under the local-start loop, each start lists the files it wrote in the project beside the report, and the next
// start reads the list, so an application's own leftovers, such as a cache's lock, are read as usual. A path outside
// the build's root is never listed and never taken from the list, and a test run keeps no list.
class EarlierStartsTest {

    private static Settings start(final Path root, final String run) {
        return Settings.parse("root=" + root + ";run=" + run + ";report=" + root.resolve("build/airgap/calls.jsonl"));
    }

    @Test
    void theNextStartOfTheLoopIsGivenTheFilesThisOneWroteInTheProject(@TempDir final Path root) throws IOException {
        final Path list = Files.createDirectories(root.resolve("build/airgap")).resolve(EarlierStarts.FILE);
        final String lock = root.resolve("temp/.ehcache-diskstore.lock").toString();
        EarlierStarts.open(start(root, "local-start"));
        EarlierStarts.note(lock);
        EarlierStarts.note("/home/me/.aws/credentials");

        assertAll(
                () -> assertThat(Files.readAllLines(list, StandardCharsets.UTF_8)).containsExactly(lock),
                () -> assertThat(EarlierStarts.open(start(root, "local-start"))).containsExactly(lock));
    }

    @Test
    void takesNoPathOutsideTheProjectFromTheListAndKeepsNoListInATestRun(@TempDir final Path root)
            throws IOException {
        final Path list = Files.createDirectories(root.resolve("build/airgap")).resolve(EarlierStarts.FILE);
        final String inside = root.resolve("work/state.bin").toString();
        Files.write(list, Arrays.asList("/home/me/.aws/credentials", root + "/../elsewhere/secret", inside),
                StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(EarlierStarts.open(start(root, "local-start"))).containsExactly(inside),
                () -> assertThat(EarlierStarts.open(start(root, "test"))).isEmpty(),
                () -> EarlierStarts.note(inside),
                () -> assertThat(Files.readAllLines(list, StandardCharsets.UTF_8)).hasSize(3));
    }
}
