package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A start is ready when its log says so, and is stopped after the waiting period, which the exercise's own time counts
// toward; one that ends first isn't ready. The project's exercise runs once it is ready, and is stopped at the time
// limit.
class ProcessStarterTest {

    private static StartResult start(final String script) throws IOException, InterruptedException {
        return ProcessStarter.builder().command(Arrays.asList("sh", "-c", script)).directory(new File("."))
                .environment(Collections.singletonMap("GREETING", "Started")).readyLog(Pattern.compile(
                        "Started \\S+ in [0-9.]+ seconds")).timeLimitSeconds(10).settleSeconds(1).build().start();
    }

    @Test
    void stopsTheStartWhenTheLoopIsInterrupted(@TempDir final Path folder) throws IOException, InterruptedException {
        final Path pid = folder.resolve("pid");
        final Thread loop = new Thread(() -> {
            try {
                start("echo $$ > '" + pid + "'; exec sleep 30");
            } catch (IOException | InterruptedException stopped) {
                // As Gradle cancelling the task does.
            }
        });
        loop.start();
        while (!Files.isRegularFile(pid) || Files.size(pid) == 0) {
            Thread.sleep(50);
        }
        loop.interrupt();
        loop.join();
        final String id = new String(Files.readAllBytes(pid), StandardCharsets.UTF_8).trim();

        assertThat(runningAfterFiveSeconds(id)).isFalse();
    }

    @SuppressFBWarnings(value = "COMMAND_INJECTION",
            justification = "The process id this test's own start wrote")
    private static boolean runningAfterFiveSeconds(final String id) throws IOException, InterruptedException {
        boolean running = true;
        for (int tries = 0; running && tries < 50; tries++) {
            running = new ProcessBuilder("sh", "-c", "kill -0 " + id).start().waitFor() == 0;
            Thread.sleep(100);
        }
        return running;
    }

    @Test
    void waitsForTheReadyLineThenStopsTheApplication() throws IOException, InterruptedException {
        final StartResult ready = start("echo \"$GREETING Orders in 1.5 seconds\"; exec sleep 30");
        final StartResult ended = start("echo failing; exit 3");

        assertAll(
                () -> assertThat(ready.isReady()).isTrue(),
                () -> assertThat(ready.getExitStatus()).as("still running when stopped").isNull(),
                () -> assertThat(ended.isReady()).isFalse(),
                () -> assertThat(ended.getExitStatus()).isEqualTo(3),
                () -> assertThat(ended.getLastOutput()).containsExactly("failing"));
    }

    @Test
    void runsTheExerciseOnceTheApplicationIsReady(@TempDir final Path folder) throws IOException,
            InterruptedException {
        final Path log = folder.resolve("exercise.log");
        final Exercise exercise = Exercise.builder().command(Arrays.asList("sh", "-c", "echo called; sleep 30"))
                .directory(folder.toFile()).timeLimitSeconds(1).log(log.toFile()).build();
        final StartResult ready = readyAtOnce(folder).settleSeconds(0).exercise(exercise).build().start();
        assertAll(
                () -> assertThat(ready.isReady()).isTrue(),
                () -> assertThat(Files.readAllLines(log, StandardCharsets.UTF_8)).containsExactly("called"));
    }

    @Test
    void countsTheExercisesTimeTowardTheSettleTime(@TempDir final Path folder) throws IOException,
            InterruptedException {
        final long began = System.nanoTime();
        final StartResult ready = readyAtOnce(folder).settleSeconds(4).exercise(() -> Thread.sleep(3000)).build()
                .start();
        final long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began);
        assertAll(
                () -> assertThat(ready.isReady()).isTrue(),
                () -> assertThat(seconds).as("the 3 s exercise and the 4 s settle time overlap, not 7 s in a row")
                        .isLessThan(6));
    }

    // An application that says it is ready at once, then runs until stopped: exec, so stopping the shell stops the
    // sleep too, where some shells leave it running, holding the output open for its 30 s
    private static ProcessStarter.ProcessStarterBuilder readyAtOnce(final Path folder) {
        return ProcessStarter.builder().command(Arrays.asList("sh", "-c",
                "echo 'Started Orders in 1.5 seconds'; exec sleep 30")).directory(folder.toFile())
                .readyLog(Pattern.compile("Started \\S+ in [0-9.]+ seconds")).timeLimitSeconds(10);
    }
}
