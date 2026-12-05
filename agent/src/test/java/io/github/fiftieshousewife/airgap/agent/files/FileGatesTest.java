package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import example.calls.CodeUnderTest;
import io.github.fiftieshousewife.airgap.agent.Call;
import io.github.fiftieshousewife.airgap.agent.RecordedCalls;
import io.github.fiftieshousewife.airgap.agent.Refusals;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.TestGate;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// The file gates, called as the hooks call them, for code outside the agent, with the gate open in refuse mode. The
// build's root is a folder git doesn't track (not the temporary folder, which is always the project's), holding a
// file this JVM didn't write through the gates: reading it, however that's done, is refused as missing.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own folder, named by it")
class FileGatesTest {

    private static final int READ_ONLY = 1;
    private static final int READ_AND_WRITE = 2;

    private final RecordedCalls recorded = new RecordedCalls();
    private Path root;
    private Path secret;

    @BeforeEach
    void openTheGate() throws IOException {
        root = Files.createDirectories(Paths.get("airgap-unit-" + UUID.randomUUID()).toAbsolutePath());
        secret = Files.write(root.resolve("secret.properties"), "password=x".getBytes(StandardCharsets.UTF_8));
        final String settings = "root=" + root + ";report=" + root.resolve("build/airgap/calls.jsonl");
        ReadGate.open(Settings.parse(settings));
        TestGate.open(recorded.decider(settings));
    }

    @AfterEach
    void closeTheGate() throws IOException {
        TestGate.open(null);
        try (Stream<Path> paths = Files.walk(root)) {
            for (final Path path : (Iterable<Path>) paths.sorted(Comparator.reverseOrder())::iterator) {
                Files.delete(path);
            }
        }
    }

    @Test
    void readsTheFileACopyMoveOrRenameStartsFrom() {
        assertAll(
                () -> assertThatThrownBy(() -> CodeUnderTest.copy(secret, root.resolve("copy")))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> CodeUnderTest.move(secret, root.resolve("moved")))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(CodeUnderTest.rename(secret.toFile(), root.resolve("renamed").toFile())).isTrue(),
                () -> assertThat(CodeUnderTest.rename(root.resolve("none").toFile(), root.resolve("x").toFile()))
                        .as("nothing there to read").isFalse(),
                () -> assertThat(CodeUnderTest.copy(root.resolve("none"), root.resolve("copy")))
                        .isEqualTo(root.resolve("copy").toString()),
                () -> assertThat(CodeUnderTest.move(root.resolve("none"), root.resolve("moved")))
                        .isEqualTo(root.resolve("moved").toString()),
                () -> assertThat(recorded.calls()).extracting(Call::getOutcome)
                        .containsExactly("refused", "refused", "refused"));
    }

    // A symbolic link's relative target is beside the link; a hard link's is from the folder the JVM runs in.
    @Test
    void readsTheFileALinkLeadsTo() {
        final Path name = secret.getFileName();
        assertAll(
                () -> assertThatThrownBy(() -> CodeUnderTest.link(root.resolve("link"), name, true))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> CodeUnderTest.link(root.resolve("hard"), secret, false))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> CodeUnderTest.link(root.resolve("elsewhere"), name, false),
                () -> CodeUnderTest.link(root.resolve("nothing"), null, true));
    }

    @Test
    void readsAFileOpenedToReadAndWrite() {
        final String path = secret.toString();
        assertAll(
                () -> assertThatThrownBy(() -> CodeUnderTest.randomAccess(path, READ_AND_WRITE))
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> CodeUnderTest.randomAccess(path, READ_ONLY))
                        .isInstanceOf(FileNotFoundException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> CodeUnderTest.channel(secret,
                        EnumSet.of(StandardOpenOption.READ, StandardOpenOption.WRITE)))
                        .isInstanceOf(NoSuchFileException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> CodeUnderTest.channel(secret, EnumSet.of(StandardOpenOption.READ)))
                        .isInstanceOf(NoSuchFileException.class),
                () -> assertThat(CodeUnderTest.channel(secret, EnumSet.of(StandardOpenOption.WRITE)))
                        .as("writes only, leaving what's there").isNull());
    }

    // Writing over a file whole, or making one, gives one holding only what this JVM wrote, once the write succeeds.
    @Test
    void countsAFileAsItsOwnOnlyOnceAWriteMadeItOrWroteOverIt() {
        final String madeButFailed = CodeUnderTest.open(root.resolve("failed").toString(), false);
        CodeUnderTest.finished(madeButFailed, false);
        final String wroteOver = CodeUnderTest.channel(secret,
                EnumSet.of(StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));
        assertAll(
                () -> assertThat(CodeUnderTest.open(secret.toString(), true)).as("appended").isNull(),
                () -> assertThat(CodeUnderTest.randomAccess(root.resolve("new").toString(), READ_AND_WRITE))
                        .as("made").isEqualTo(root.resolve("new").toString()),
                () -> assertThat(ReadGate.wouldBeThere(madeButFailed)).as("failed").isFalse(),
                () -> assertThat(wroteOver).isEqualTo(secret.toString()),
                () -> assertThat(ReadGate.wouldBeThere(wroteOver)).as("not yet written").isFalse(),
                () -> {
                    CodeUnderTest.finished(wroteOver, true);
                    assertThat(ReadGate.wouldBeThere(wroteOver)).as("written over").isTrue();
                });
    }

    @Test
    void countsAFileOrFolderMadeOrRenamedToAsItsOwn() {
        final Path folder = root.resolve("made");
        WrittenFiles.made(folder, true);
        WrittenFiles.made(root.resolve("not-made").toFile(), false);
        WrittenFiles.made((Path) null, true);
        assertAll(
                () -> assertThat(ReadGate.wouldBeThere(folder.toString())).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(root.resolve("not-made").toString())).isFalse());
    }
}
