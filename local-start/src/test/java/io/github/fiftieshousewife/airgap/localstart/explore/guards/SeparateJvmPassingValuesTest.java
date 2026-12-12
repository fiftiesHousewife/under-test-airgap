package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The trial run in a JVM of its own, here this test's own java and class path, with no agent
class SeparateJvmPassingValuesTest {

    private static final Guard NOT_ACTIVE = Guard.builder()
            .entity("io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Member")
            .method("isNotActive").passes(false).candidates(Arrays.asList(1, 100, 300, 600)).build();

    @TempDir
    Path folder;

    private static List<String> command(final String program) {
        return Arrays.asList(new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(), "-cp",
                System.getProperty("java.class.path"), program);
    }

    private SeparateJvmPassingValues values() {
        return new SeparateJvmPassingValues(command(PassingValuesProgram.class.getName()), folder.toFile());
    }

    @Test
    void findsTheValueThatPassesTheCheckInAJvmOfItsOwn() {
        assertThat(values().valueFor(NOT_ACTIVE,
                "status")).contains("300");
    }

    @Test
    void putsACheckToAJvmOnceARun() {
        final SeparateJvmPassingValues values = values();
        values.valueFor(NOT_ACTIVE, "status");
        final File asked = folder.resolve("passing-values-asked.jsonl").toFile();
        final boolean marked = asked.setLastModified(0);

        assertAll(
                () -> assertThat(values.valueFor(NOT_ACTIVE, "status")).contains("300"),
                () -> assertThat(marked && asked.lastModified() == 0).isTrue());
    }

    @Test
    void findsNothingWhenNoValuePasses() {
        assertThat(values()
                .valueFor(NOT_ACTIVE.toBuilder().clearCandidates().candidates(Arrays.asList(100)).build(), "status"))
                .isEmpty();
    }

    @Test
    void findsNothingWhenTheJvmFailsToRun() {
        assertThat(new SeparateJvmPassingValues(command("a.Missing"), folder.toFile()).valueFor(NOT_ACTIVE,
                "status")).isEmpty();
    }

    @Test
    void runsNothingWithNoCommand() {
        assertAll(
                () -> assertThat(new SeparateJvmPassingValues(Collections.emptyList(), folder.toFile())
                        .valueFor(NOT_ACTIVE, "status")).isEmpty(),
                () -> assertThat(folder.resolve("passing-values-asked.jsonl")).doesNotExist());
    }
}
