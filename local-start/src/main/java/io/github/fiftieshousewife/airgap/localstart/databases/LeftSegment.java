package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

// The shared memory segment a killed Postgres server left behind. Postgres frees its segment only when it stops
// cleanly, and macOS allows 32 segments in all, so a few killed servers stop every later server on the machine from
// starting. Each server's postmaster.pid names its process on its first line and its segment's key and id on its
// seventh. Before a server starts in a folder, the segment named there is removed, if its process is gone.
final class LeftSegment {

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final int PROCESS_LINE = 0;
    private static final int SEGMENT_LINE = 6;
    private static final int STOP_SECONDS = 10;
    private static final Pattern NUMBER = Pattern.compile("[0-9]+");

    private LeftSegment() {
    }

    // Removes the segment the server that wrote this file left, when that server is gone; false if there was none
    static boolean removedFor(final File pidFile) throws IOException, InterruptedException {
        final String segment = segmentOf(pidFile);
        if (segment == null) {
            return false;
        }
        return ran("ipcrm", "-m", segment) == 0;
    }

    // The id of the segment the file names, or null when the file is missing or its server still runs
    static String segmentOf(final File pidFile) throws IOException, InterruptedException {
        if (!pidFile.isFile()) {
            return null;
        }
        final List<String> lines = Files.readAllLines(pidFile.toPath(), StandardCharsets.UTF_8);
        if (lines.size() <= SEGMENT_LINE || isRunning(lines.get(PROCESS_LINE).trim())) {
            return null;
        }
        return idIn(lines.get(SEGMENT_LINE));
    }

    // The segment's id from a line holding its key and id, or null when the line holds something else
    private static String idIn(final String line) {
        final String[] keyAndId = SPACES.split(line.trim());
        return keyAndId.length == 2 && NUMBER.matcher(keyAndId[1]).matches() ? keyAndId[1] : null;
    }

    // A process line that isn't a number is treated as running, so nothing is removed for it
    private static boolean isRunning(final String process) throws InterruptedException {
        return !NUMBER.matcher(process).matches() || ran("kill", "-0", process) == 0;
    }

    // The command's exit value, or -1 when it didn't end in time or the machine has no such program
    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "Fixed programs, each given a number read as one")
    static int ran(final String... command) throws InterruptedException {
        try {
            final Process process = new ProcessBuilder(command).redirectErrorStream(true)
                    .redirectOutput(new File("/dev/null")).start();
            if (!process.waitFor(STOP_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return -1;
            }
            return process.exitValue();
        } catch (IOException noSuchProgram) {
            return -1;
        }
    }
}
