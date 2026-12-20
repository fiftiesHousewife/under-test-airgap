package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// The method runs' JVM: a question written as a line, its answer the next line it writes that starts with the
// answer's mark, every other line it writes kept in the log. An answer not back in 30 seconds stops it
final class RunningJvm implements AutoCloseable {

    private static final int SECONDS_FOR_AN_ANSWER = 30;
    private final Process process;
    private final Writer questions;
    private final BufferedReader answers;
    private final File log;
    private final ExecutorService reading = Executors.newSingleThreadExecutor();

    private RunningJvm(final Process process, final File log) {
        this.process = process;
        this.questions = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
        this.answers = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        this.log = log;
    }

    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "The build's own start command, as the start")
    static RunningJvm start(final List<String> command, final File log) throws IOException {
        return new RunningJvm(new ProcessBuilder(command).redirectErrorStream(true).start(), log);
    }

    String answer(final String question) throws IOException {
        questions.write(question);
        questions.write(System.lineSeparator());
        questions.flush();
        try {
            return reading.submit(this::nextAnswer).get(SECONDS_FOR_AN_ANSWER, TimeUnit.SECONDS);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new IOException(stopped);
        } catch (ExecutionException | TimeoutException unanswered) {
            throw new IOException(unanswered);
        }
    }

    @Override
    public void close() {
        reading.shutdownNow();
        process.destroyForcibly();
    }

    private String nextAnswer() throws IOException {
        for (String line = answers.readLine(); line != null; line = answers.readLine()) {
            if (line.startsWith(MethodRunsProgram.ANSWER)) {
                return line.substring(MethodRunsProgram.ANSWER.length());
            }
            Files.write(log.toPath(), Collections.singletonList(line), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        throw new IOException("the method runs' JVM ended");
    }
}
