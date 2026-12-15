package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

// The System V shared memory segments Postgres needs one of to start. A machine allows a fixed number (macOS 32, in
// kern.sysv.shmmni; Linux usually 4096, in /proc/sys/kernel/shmmni), and a server killed without stopping keeps its
// own, so a machine can run out. Checked before a server starts, since Postgres then fails with little said. Where
// the count or the limit can't be read, the server is started and says for itself.
final class SharedMemory {

    static final String NONE_FREE = " shared memory segments this machine allows are held, so none is free for a"
            + " Postgres server. List them with `ipcs -m -a`, and remove each one no process is attached to (its"
            + " NATTCH is 0) with `ipcrm -m <its ID>`.";
    private static final Pattern DIGITS = Pattern.compile("[0-9]{1,9}");
    private static final Pattern SEGMENT = Pattern.compile("^(?:m\\s|0x).*");
    private static final Path LINUX_LIMIT = new File("/proc/sys/kernel/shmmni").toPath();
    private static final int SECONDS = 10;

    private SharedMemory() {
    }

    static void requireFree() throws IOException, InterruptedException {
        LeftSegments.removeAll();
        final String why = whyNoneIsFree(limit(), segmentsIn(output("ipcs", "-m")));
        if (why != null) {
            throw new IOException(why);
        }
    }

    // Why no server can start, or null when a segment is free or the limit isn't known
    static String whyNoneIsFree(final int limit, final int held) {
        return limit > 0 && held >= limit ? "all " + limit + NONE_FREE : null;
    }

    // How many segments ipcs lists: a line each, starting "m" on macOS and with the key, "0x...", on Linux
    static int segmentsIn(final List<String> ipcs) {
        return (int) ipcs.stream().filter(line -> SEGMENT.matcher(line).matches()).count();
    }

    // The most segments the machine allows, or 0 when it can't be read
    private static int limit() throws InterruptedException {
        final List<String> lines = Files.isReadable(LINUX_LIMIT) ? linesOf(LINUX_LIMIT)
                : output("sysctl", "-n", "kern.sysv.shmmni");
        return number(lines.isEmpty() ? "" : lines.get(0).trim());
    }

    static int number(final String text) {
        return DIGITS.matcher(text).matches() ? Integer.parseInt(text) : 0;
    }

    private static List<String> linesOf(final Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            return Arrays.asList();
        }
    }

    // What the program printed, or nothing when it can't be run or doesn't end
    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "Fixed programs with fixed arguments")
    static List<String> output(final String... command) throws InterruptedException {
        try {
            final Path printed = Files.createTempFile("airgap-shared-memory", ".txt");
            try {
                final Process process = new ProcessBuilder(command).redirectErrorStream(true)
                        .redirectOutput(printed.toFile()).start();
                if (!process.waitFor(SECONDS, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    return Arrays.asList();
                }
                return linesOf(printed);
            } finally {
                Files.deleteIfExists(printed);
            }
        } catch (IOException notRun) {
            return Arrays.asList();
        }
    }
}
