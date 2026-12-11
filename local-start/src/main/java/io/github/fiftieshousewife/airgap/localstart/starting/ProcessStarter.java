package io.github.fiftieshousewife.airgap.localstart.starting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * Starts the application as a program, after what must come first, if anything (a database made fresh): waits for
 * the log line that says it is ready, or for it to end, or for the time limit; once ready, runs the project's
 * exercise, if it has one (see {@link Exercise}), then waits for work that starts later (scheduled jobs, clients that
 * connect on first use) until the settle time has passed since it was ready, the exercise's time included; then stops
 * it. Its whole output goes to the log file given, if one is.
 */
@Builder(toBuilder = true)
public final class ProcessStarter implements Starter {

    private static final int STOP_SECONDS = 20;

    private final List<String> command;
    private final File directory;
    private final Map<String, String> environment;
    private final Pattern readyLog;
    private final int timeLimitSeconds;
    private final int settleSeconds;
    private final File log;
    private final Exerciser exercise;
    private final Exerciser before;

    // Stopped by Ctrl-C, a cancelled build or an error, the start is stopped too, never left running.
    @Override
    @SuppressFBWarnings(value = "COMMAND_INJECTION",
            justification = "The build's own start task's command, which the build would run itself")
    public StartResult start() throws IOException, InterruptedException {
        if (before != null) {
            before.run();
        }
        final ProcessBuilder builder = new ProcessBuilder(command).directory(directory).redirectErrorStream(true);
        builder.environment().putAll(environment == null ? Collections.<String, String>emptyMap() : environment);
        final Process process = builder.start();
        final Thread stopper = new Thread(process::destroyForcibly, "airgap-local-start-stop");
        Runtime.getRuntime().addShutdownHook(stopper);
        try {
            return watch(process);
        } finally {
            process.destroyForcibly();
            removeHook(stopper);
        }
    }

    private static void removeHook(final Thread stopper) {
        try {
            Runtime.getRuntime().removeShutdownHook(stopper);
        } catch (IllegalStateException shuttingDown) {
            // The JVM is already stopping, and the hook stops the start.
        }
    }

    private StartResult watch(final Process process) throws IOException, InterruptedException {
        final List<String> output = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch ready = new CountDownLatch(1);
        final Thread reader = new Thread(() -> read(process, output, ready), "airgap-local-start-output");
        reader.setDaemon(true);
        reader.start();
        final boolean wasReady = awaitReadyOrEnd(process, ready);
        if (wasReady) {
            exercised(process);
        }
        final Integer status = process.isAlive() ? null : process.exitValue();
        if (status != null) {
            // Ended by itself: its last lines are read before destroying it closes its output
            reader.join(TimeUnit.SECONDS.toMillis(STOP_SECONDS));
        }
        stop(process);
        reader.join(TimeUnit.SECONDS.toMillis(STOP_SECONDS));
        final List<String> all = copy(output);
        writeLog(all);
        return new StartResult(wasReady && status == null, status, Failures.shown(all, log));
    }

    // Runs the project's exercise, if it has one, then waits for work that starts later, for what is left of the settle
    // time once the exercise has taken its share: work that starts later has had the exercise's time to start
    private void exercised(final Process process) throws IOException, InterruptedException {
        final long began = System.nanoTime();
        if (exercise != null) {
            exercise.run();
        }
        final long left = TimeUnit.SECONDS.toNanos(settleSeconds) - (System.nanoTime() - began);
        if (left > 0) {
            process.waitFor(left, TimeUnit.NANOSECONDS);
        }
    }

    // Ready first, or the program ended, or the time ran out.
    private boolean awaitReadyOrEnd(final Process process, final CountDownLatch ready) throws InterruptedException {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeLimitSeconds);
        while (process.isAlive() && System.nanoTime() < deadline) {
            if (ready.await(100, TimeUnit.MILLISECONDS)) {
                return true;
            }
        }
        return ready.getCount() == 0;
    }

    private void read(final Process process, final List<String> output, final CountDownLatch ready) {
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(process.getInputStream(),
                Charset.defaultCharset()))) {
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                output.add(line);
                if (readyLog.matcher(line).find()) {
                    ready.countDown();
                }
            }
        } catch (IOException closed) {
            // The program was stopped: its output ends here.
        }
    }

    private static void stop(final Process process) throws InterruptedException {
        process.destroy();
        Processes.finished(process, STOP_SECONDS);
    }

    private static List<String> copy(final List<String> output) {
        synchronized (output) {
            return new ArrayList<>(output);
        }
    }

    // The start's whole output, for a person to read when the loop stops.
    private void writeLog(final List<String> all) throws IOException {
        if (log != null) {
            TextFiles.write(log, all);
        }
    }
}
