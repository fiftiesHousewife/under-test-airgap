package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A run that is cancelled leaves no Postgres behind: the server stops when its input ends, as it does when the JVM
// that started it is killed outright, and a server that stops cleanly removes its postmaster.pid and frees its shared
// memory segment. A server whose own JVM is killed outright keeps running, and is stopped before its folder is used
// again. Starts a real Postgres, which needs shared memory.
@Tag("slow")
@SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "This JVM's own java, on its own class path")
@Timeout(value = 6, unit = TimeUnit.MINUTES)
@Tag("no-sandbox")
class CancelledRunTest {

    private static final long POLL_MILLIS = 200;

    private static boolean within(final int seconds, final BooleanSupplier holds) throws InterruptedException {
        final long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (!holds.getAsBoolean() && System.nanoTime() < until) {
            Thread.sleep(POLL_MILLIS);
        }
        return holds.getAsBoolean();
    }

    @Test
    void theServerStopsWhenTheJvmThatStartedItIsKilled(@TempDir final Path root)
            throws IOException, InterruptedException {
        final File folder = root.resolve("postgres-orders").toFile();
        final File running = new File(folder, "data/postmaster.pid");
        final Process loop = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp",
                System.getProperty("java.class.path"), LoopThatIsKilled.class.getName(), folder.getPath())
                .redirectErrorStream(true).redirectOutput(root.resolve("loop.log").toFile()).start();
        final boolean started = within(180,
                () -> new File(folder, PostgresServer.SERVER_FILE).isFile() && running.isFile());
        loop.destroyForcibly().waitFor();

        assertThat(started && within(60, () -> !running.exists())).as("started: %s, then stopped", started).isTrue();
    }

    @Test
    void aServerLeftRunningByAKilledJvmIsStoppedBeforeItsFolderIsUsedAgain(@TempDir final Path root)
            throws IOException, InterruptedException {
        final File folder = root.resolve("postgres-orders").toFile();
        final File running = new File(folder, "data/postmaster.pid");
        final Process server = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(),
                "-cp", System.getProperty("java.class.path"), PostgresServer.class.getName(), folder.getPath(),
                "orders").redirectErrorStream(true).redirectOutput(root.resolve("server.log").toFile()).start();
        final boolean started = within(180,
                () -> new File(folder, PostgresServer.SERVER_FILE).isFile() && running.isFile());
        server.destroyForcibly().waitFor();
        final String left = LeftServer.processIn(running);

        try (ServerFolder again = ServerFolder.free(root.toFile(), "orders")) {
            assertAll(
                    () -> assertThat(started).as("the server started").isTrue(),
                    () -> assertThat(left).as("the process left running").isNotNull(),
                    () -> assertThat(LeftSegment.ran("kill", "-0", left)).as("that process still runs").isNotZero(),
                    () -> assertThat(running).doesNotExist(),
                    () -> assertThat(again.getFolder()).isDirectory());
        }
    }
}
