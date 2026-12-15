package io.github.fiftieshousewife.airgap.maven;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// When the build ends, the calls its runs made that the baseline doesn't list are named; with
// -Dairgap.baseline=update they're added to it, which starts one if there is none.
class BaselineReportsTest {

    private static final String KNOWN = "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}";
    private static final String NEW = "{\"kind\":\"host-lookup\",\"target\":\"new.example.invalid\"}";

    private static File write(final Path file, final String... entries) throws IOException {
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        Files.write(file, ("{\"baseline\":[\n" + String.join(",\n", entries) + "\n]}\n")
                .getBytes(StandardCharsets.UTF_8));
        return file.toFile();
    }

    @Test
    void namesTheCallsTheBaselineDoesntListAndAddsThemOnlyWhenAsked(@TempDir final Path root) throws IOException {
        final File baseline = write(root.resolve(BaselineFile.COMMITTED), KNOWN);
        write(root.resolve("target/airgap/surefire-default-test").resolve(BaselineFile.WRITTEN_BY_A_RUN), KNOWN, NEW);
        final List<File> runs = Collections.singletonList(root.resolve("target/airgap/surefire-default-test")
                .toFile());

        final List<String> named = BaselineReports.of(runs, baseline, false);
        final List<String> unchanged = Files.readAllLines(baseline.toPath());
        final List<String> updated = BaselineReports.of(runs, baseline, true);

        assertAll(
                () -> assertThat(named).hasSize(2).last().isEqualTo("  " + NEW),
                () -> assertThat(unchanged).doesNotContain(NEW),
                () -> assertThat(updated.get(0)).startsWith("airgap: added 1 calls"),
                () -> assertThat(BaselineFile.entries(baseline)).containsExactlyInAnyOrder(KNOWN, NEW),
                () -> assertThat(BaselineReports.of(runs, baseline, true)).as("nothing new the second time").isEmpty());
    }

    @Test
    void saysNothingWithoutABaselineUnlessAskedToStartOne(@TempDir final Path root) throws IOException {
        final File baseline = root.resolve(BaselineFile.COMMITTED).toFile();
        write(root.resolve("run").resolve(BaselineFile.WRITTEN_BY_A_RUN), NEW);
        final List<File> runs = Collections.singletonList(root.resolve("run").toFile());

        assertAll(
                () -> assertThat(BaselineReports.of(runs, baseline, false)).isEmpty(),
                () -> assertThat(BaselineReports.of(runs, baseline, true)).hasSize(2),
                () -> assertThat(BaselineFile.entries(baseline)).containsExactly(NEW));
    }
}
