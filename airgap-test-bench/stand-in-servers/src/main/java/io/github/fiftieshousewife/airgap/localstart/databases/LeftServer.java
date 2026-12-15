package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

// The Postgres server a killed loop left running. A server stops when its input ends, but when the JVM around it is
// killed outright, Postgres itself keeps running, holding its port, its data and its shared memory segment. Its
// postmaster.pid names its process on its first line. Before a server starts in a folder, the process named there is
// stopped, only if it is a Postgres on that folder's data: first asked to (SIGINT, which Postgres answers by ending
// every connection and stopping cleanly), then killed if it hasn't stopped in time. Where the machine has no ps or
// kill, nothing is stopped.
final class LeftServer {

    private static final int STOP_SECONDS = 20;
    private static final long POLL_MILLIS = 200;
    private static final Pattern NUMBER = Pattern.compile("[0-9]+");

    private LeftServer() {
    }

    // Whether a server was running on the data folder this file is in, and has been stopped
    static boolean stopped(final File pidFile) throws IOException, InterruptedException {
        final String process = processIn(pidFile);
        if (process == null || !isPostgresOn(pidFile.getParentFile(), said("ps", "-p", process, "-o", "args="))) {
            return false;
        }
        LeftSegment.ran("kill", "-INT", process);
        if (!goneWithin(STOP_SECONDS, process)) {
            LeftSegment.ran("kill", "-KILL", process);
            goneWithin(STOP_SECONDS, process);
        }
        return true;
    }

    // The process the file names, or null when the file is missing or its first line isn't a number
    static String processIn(final File pidFile) throws IOException {
        if (!pidFile.isFile()) {
            return null;
        }
        final List<String> lines = Files.readAllLines(pidFile.toPath(), StandardCharsets.UTF_8);
        final String first = lines.isEmpty() ? "" : lines.get(0).trim();
        return NUMBER.matcher(first).matches() ? first : null;
    }

    // Whether a process's command line is Postgres started on this data folder: a process number is used again once
    // its process ends, so the number alone could name some other program
    static boolean isPostgresOn(final File data, final String commandLine) {
        return commandLine.contains("postgres") && commandLine.contains(data.getAbsolutePath());
    }

    private static boolean goneWithin(final int seconds, final String process)
            throws IOException, InterruptedException {
        final long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (LeftSegment.ran("kill", "-0", process) == 0) {
            if (System.nanoTime() > until) {
                return false;
            }
            Thread.sleep(POLL_MILLIS);
        }
        return true;
    }

    // The first line the command prints, or nothing when it prints none or can't be run
    @SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "A fixed program, given a number read as one")
    private static String said(final String... command) throws InterruptedException {
        try {
            final Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            try (BufferedReader output = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                final String line = output.readLine();
                process.waitFor(STOP_SECONDS, TimeUnit.SECONDS);
                return line == null ? "" : line;
            }
        } catch (IOException noSuchProgram) {
            return "";
        }
    }
}
