package io.github.fiftieshousewife.airgap.localstart.databases;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

// Asks a running PostgresServer, on its input, for a database made fresh, and waits until its file says how many it
// has done; throws with Postgres's reason if the last couldn't be, such as a schema statement Postgres refused.
final class FreshRequests {

    private static final long POLL_MILLIS = 100;

    private final Process process;
    private final File file;
    private final long timeLimitMillis;
    private int asked;

    FreshRequests(final Process process, final File file, final long timeLimitMillis) {
        this.process = process;
        this.file = file;
        this.timeLimitMillis = timeLimitMillis;
    }

    void ask(final String database, final File schema) throws IOException, InterruptedException {
        asked++;
        final String line = database + "\t" + (schema == null ? "" : schema.getAbsolutePath()) + "\n";
        process.getOutputStream().write(line.getBytes(StandardCharsets.UTF_8));
        process.getOutputStream().flush();
        final String why = awaitDone();
        if (!why.isEmpty()) {
            throw new IOException("airgap: the schema " + schema + " didn't run on the local Postgres: " + why);
        }
    }

    // Why the last asked for failed, or nothing, once the server has done it
    private String awaitDone() throws IOException, InterruptedException {
        final long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeLimitMillis);
        while (System.nanoTime() < until && process.isAlive()) {
            final String why = whyIfDone();
            if (why != null) {
                return why;
            }
            Thread.sleep(POLL_MILLIS);
        }
        throw new IOException("airgap: the local Postgres didn't make its database fresh in time");
    }

    // Why the last asked for failed, or nothing, if the server's file says it has done it; else null
    private String whyIfDone() throws IOException {
        final String[] said = file.isFile()
                ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).split("\n", 2)
                : new String[] {""};
        if (!String.valueOf(asked).equals(said[0].trim())) {
            return null;
        }
        return said.length > 1 ? said[1].trim() : "";
    }
}
