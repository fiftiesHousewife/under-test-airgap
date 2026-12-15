package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import example.airgap.files.LeftFile;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.junit.jupiter.api.Test;

// A file a fresh checkout on a fresh machine wouldn't have is refused as missing, through every route to reading one:
// here a file in /etc that the operating system's own short list doesn't name. Files in source control, the build's
// own and the JVM's own writes are read as usual.
class FileReadsTest {

    private static final String REFUSED = "refused by the airgap agent";
    private static final String NOT_IN_SOURCE_CONTROL = "/etc/shells";

    private static void assumeTheFileIsThere() {
        assumeTrue(Files.isRegularFile(Paths.get(NOT_IN_SOURCE_CONTROL)),
                "this system has no " + NOT_IN_SOURCE_CONTROL);
    }

    @Test
    void refusesAFileAFreshCheckoutWouldntHaveThroughEveryRoute() {
        assumeTheFileIsThere();
        final Path path = Paths.get(NOT_IN_SOURCE_CONTROL);

        assertAll(
                () -> assertThatThrownBy(() -> new FileInputStream(NOT_IN_SOURCE_CONTROL).close())
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(REFUSED),
                () -> assertThatThrownBy(() -> new RandomAccessFile(NOT_IN_SOURCE_CONTROL, "r").close())
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(REFUSED),
                () -> assertThatThrownBy(() -> Files.readAllBytes(path))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(REFUSED),
                () -> assertThatThrownBy(() -> FileChannel.open(path, StandardOpenOption.READ).close())
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(REFUSED),
                () -> assertThat(ReportLines.aboutExactly(NOT_IN_SOURCE_CONTROL)).filteredOn(line ->
                        line.contains("\"caller\":\"example.airgap.FileReadsTest.")).hasSizeGreaterThanOrEqualTo(4)
                        .allMatch(line -> line.contains("\"kind\":\"file-read\"")
                                && line.contains("\"outcome\":\"refused\"")));
    }

    @Test
    void readsFilesInSourceControlAndItsOwnWrites() throws IOException {
        final File written = new File("airgap-written-" + UUID.randomUUID() + ".txt");
        Files.write(written.toPath(), "written".getBytes(StandardCharsets.UTF_8));
        try {
            assertAll(
                    () -> assertThat(Files.readAllBytes(Paths.get("build.gradle.kts"))).as("tracked").isNotEmpty(),
                    () -> assertThat(Files.readAllBytes(written.toPath())).as("written by this JVM").isNotEmpty(),
                    () -> assertThat(ReportLines.matching(line -> line.contains("\"kind\":\"file-read\"")
                            && line.contains("readsFilesInSourceControlAndItsOwnWrites"))).isEmpty());
        } finally {
            Files.delete(written.toPath());
        }
    }

    // What a JVM of its own, started as this kind of run, does with the file in the folder: LeftFile's one line
    private static String started(final String run, final String mode, final Path folder)
            throws IOException, InterruptedException {
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=report="
                + Paths.get("build", "earlier-starts", "calls.jsonl").toAbsolutePath() + ";run=" + run + ";root="
                + Paths.get("").toAbsolutePath(), "-cp", System.getProperty("java.class.path"),
                LeftFile.class.getName(), mode, folder.toString()).output.trim();
    }

    @Test
    void underTheLoopAStartReadsAFileAnEarlierStartLeftInTheProject() throws IOException, InterruptedException {
        final Path folder = Paths.get("left-by-a-start-" + UUID.randomUUID()).toAbsolutePath();
        try {
            started("local-start", "write", folder);
            final String nextStart = started("local-start", "read", folder);
            final String testRun = started("test", "read", folder);
            assertAll(
                    () -> assertThat(nextStart).endsWith("read: left by a start"),
                    () -> assertThat(testRun).as("a test run is a fresh checkout").endsWith("not read: "
                            + "NoSuchFileException"));
        } finally {
            Files.deleteIfExists(folder.resolve(LeftFile.NAME));
            Files.deleteIfExists(folder);
        }
    }
}
