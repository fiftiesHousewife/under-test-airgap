package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileProgramTest {

    @TempDir
    Path folder;

    private static FileProgram echoes(final File log, final long seconds, final String... before) {
        final List<String> command = new ArrayList<>(Arrays.asList(new File(System.getProperty("java.home"),
                "bin/java").getAbsolutePath(), "-cp", System.getProperty("java.class.path"), Echoes.class.getName()));
        command.addAll(Arrays.asList(before));
        return FileProgram.builder().command(command).output(ProcessBuilder.Redirect.appendTo(log)).seconds(seconds)
                .build();
    }

    @Test
    void writesTheLinesToTheFirstFileAndEndsWithTheSecondAsTheProgramWroteIt()
            throws IOException, InterruptedException {
        final File in = folder.resolve("made/in.txt").toFile();
        final File out = folder.resolve("made/out.txt").toFile();
        final boolean ended = echoes(folder.resolve("log").toFile(), 60).run(Arrays.asList("a", "b"), in, out);

        assertAll(
                () -> assertThat(ended).isTrue(),
                () -> assertThat(Files.readAllLines(in.toPath(), StandardCharsets.UTF_8)).containsExactly("a", "b"),
                () -> assertThat(Files.readAllLines(out.toPath(), StandardCharsets.UTF_8)).containsExactly("A", "B"));
    }

    @Test
    void clearsTheSecondFileBeforeTheProgramRunsSoAProgramThatFailsLeavesNone()
            throws IOException, InterruptedException {
        final File out = folder.resolve("out.txt").toFile();
        Files.write(out.toPath(), Arrays.asList("stale"), StandardCharsets.UTF_8);
        echoes(folder.resolve("log").toFile(), 60, "not-a-number").run(Arrays.asList("a"), folder.resolve("in.txt")
                .toFile(), out);

        assertThat(out).doesNotExist();
    }

    @Test
    void endsAProgramThatTakesLongerThanItsTime() throws IOException, InterruptedException {
        assertThat(echoes(folder.resolve("log").toFile(), 1, "30").run(Arrays.asList("a"),
                folder.resolve("in.txt").toFile(), folder.resolve("out.txt").toFile())).isFalse();
    }
}
