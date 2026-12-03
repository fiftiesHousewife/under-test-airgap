package io.github.fiftieshousewife.airgap.localstart.starting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.Builder;

/**
 * A program the project gives the loop to run once a start is ready, such as a script calling the application's
 * pages, so the application sends what it sends only when used, as Books-Management-System sends all its SQL. Run in
 * the build's root, its output to a log; stopped at the time limit.
 */
@Builder
public final class Exercise implements Exerciser {

    private final List<String> command;
    private final File directory;
    private final int timeLimitSeconds;
    private final File log;

    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "The project's own command, from its settings")
    @Override
    public void run() throws IOException, InterruptedException {
        Files.createDirectories(log.getAbsoluteFile().getParentFile().toPath());
        final Process process = new ProcessBuilder(command).directory(directory).redirectErrorStream(true)
                .redirectOutput(log).start();
        if (!process.waitFor(timeLimitSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor();
        }
    }
}
