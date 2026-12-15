package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Refusals;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Files git doesn't track, that this JVM didn't write: the build makes them before the tests start, as a local
// credentials file would be. In the project, writing to one goes ahead, as any write there does, but each way of
// reading what's in it is refused as missing: opening it to read and write, reading it as a zip file, and copying,
// moving, renaming or linking it, which makes another path that reads it. A file only counts as this JVM's own once a
// write made it or wrote over it whole; outside the project, where writes are refused, a refused write leaves it not.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The tests' own fixed paths, made by the build")
class FileReadRoutesTest {

    private static final Path UNTRACKED = Paths.get(System.getProperty("airgap.test.untracked"));
    private static final Path TO_WRITE_OVER = Paths.get(System.getProperty("airgap.test.untrackedToWriteOver"));
    private static final Path OUTSIDE = Paths.get(System.getProperty("airgap.test.untrackedOutside"));

    private static Path beside(final String suffix) {
        return UNTRACKED.resolveSibling(UNTRACKED.getFileName() + suffix);
    }

    private static boolean refusedReading(final Path file) throws IOException {
        return ReportLines.aboutExactly(file.toString()).stream().anyMatch(line ->
                line.contains("\"kind\":\"file-read\"") && line.contains("\"outcome\":\"refused\""));
    }

    @Test
    void refusesOpeningItToReadAndWriteOrAsAZipFile() {
        assertAll(
                () -> assertThatThrownBy(() -> new RandomAccessFile(UNTRACKED.toFile(), "rw").close())
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> FileChannel.open(UNTRACKED, StandardOpenOption.READ,
                        StandardOpenOption.WRITE).close())
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> new ZipFile(UNTRACKED.toFile()).close())
                        .isInstanceOf(IOException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(refusedReading(UNTRACKED)).isTrue());
    }

    // Beside it, so a rename or move can't fail for being to another file system.
    @Test
    void refusesCopyingMovingAndRenamingIt(@TempDir final Path folder) {
        assertAll(
                () -> assertThat(UNTRACKED.toFile().renameTo(beside("-renamed").toFile())).isFalse(),
                () -> assertThatThrownBy(() -> Files.move(UNTRACKED, beside("-moved")))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> Files.copy(UNTRACKED, folder.resolve("copy")))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(UNTRACKED).as("left where it was").exists(),
                () -> assertThat(beside("-renamed")).doesNotExist(),
                () -> assertThat(beside("-moved")).doesNotExist(),
                () -> assertThat(folder).as("nothing made").isEmptyDirectory());
    }

    // A relative target is beside the link.
    @Test
    void refusesLinkingToIt(@TempDir final Path folder) {
        assertAll(
                () -> assertThatThrownBy(() -> Files.createSymbolicLink(folder.resolve("link"), UNTRACKED))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> Files.createSymbolicLink(beside("-link"), UNTRACKED.getFileName()))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> Files.createLink(folder.resolve("hard-link"), UNTRACKED))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(beside("-link")).doesNotExist(),
                () -> assertThat(folder).as("nothing made").isEmptyDirectory());
    }

    // Appending leaves what was there, so the file is still not this JVM's own.
    @Test
    void stillRefusesReadingItAfterAppendingToIt() throws IOException {
        try (FileOutputStream appending = new FileOutputStream(UNTRACKED.toFile(), true)) {
            appending.write('\n');
        }
        assertThatThrownBy(() -> new FileInputStream(UNTRACKED.toFile()).close())
                .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED);
    }

    @Test
    void readsBackAFileItWroteOverWhole() throws IOException {
        Files.write(TO_WRITE_OVER, "written by this JVM".getBytes(StandardCharsets.UTF_8));
        assertThat(new String(Files.readAllBytes(TO_WRITE_OVER), StandardCharsets.UTF_8))
                .isEqualTo("written by this JVM");
    }

    // Writing over it whole would make it this JVM's own, had the write not been refused.
    @Test
    void stillRefusesReadingAFileAfterAWriteToItIsRefused() {
        assertAll(
                () -> assertThatThrownBy(() -> new FileOutputStream(OUTSIDE.toFile()).close())
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> new FileInputStream(OUTSIDE.toFile()).close())
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(refusedReading(OUTSIDE)).isTrue());
    }

    @Test
    void readsBackACopyOfAFileItMayRead(@TempDir final Path folder) throws IOException {
        final Path copy = Paths.get("airgap-copied-" + folder.getFileName() + ".kts");
        Files.copy(Paths.get("build.gradle.kts"), copy);
        try {
            assertThat(Files.readAllBytes(copy)).isNotEmpty();
        } finally {
            Files.delete(copy);
        }
    }
}
