package io.github.fiftieshousewife.airgap.localstart.starting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/**
 * One of the loop's programs run in a JVM of its own on two files, named after its command: the lines it reads
 * written to the first, the second, which it writes, cleared first; its output sent where it is told, and given a time
 * to end in.
 */
@Builder
public final class FileProgram {

    private final List<String> command;
    private final ProcessBuilder.Redirect output;
    private final long seconds;

    /**
     * @param lines what it reads, one a line
     * @param in the file they are written to
     * @param out the file it writes, cleared first
     * @return whether it ended in time; if not, it has been ended
     * @throws IOException if a file can't be written or the program can't be started
     * @throws InterruptedException if the build is stopped while waiting
     */
    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "The build's own start command, as the start")
    public boolean run(final List<String> lines, final File in, final File out)
            throws IOException, InterruptedException {
        final File folder = in.getAbsoluteFile().getParentFile();
        if (folder != null) {
            Files.createDirectories(folder.toPath());
        }
        Files.write(in.toPath(), lines, StandardCharsets.UTF_8);
        Files.deleteIfExists(out.toPath());
        final List<String> run = new ArrayList<>(command);
        run.add(in.getAbsolutePath());
        run.add(out.getAbsolutePath());
        return Processes.finished(new ProcessBuilder(run).redirectErrorStream(true).redirectOutput(output).start(),
                seconds);
    }
}
