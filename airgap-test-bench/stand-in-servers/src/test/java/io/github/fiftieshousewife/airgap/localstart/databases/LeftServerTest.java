package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Only a Postgres running on a folder's own data is stopped: never a process that merely has the number named. */
class LeftServerTest {

    private static File pidFile(final Path data, final String process) throws IOException {
        return Files.write(data.resolve("postmaster.pid"), (process + "\n/data\n").getBytes(StandardCharsets.UTF_8))
                .toFile();
    }

    @Test
    void aCommandLineIsALeftServerOnlyWhenItIsPostgresOnThisDataFolder(@TempDir final Path data) {
        final String here = data.toFile().getAbsolutePath();
        assertAll(
                () -> assertThat(LeftServer.isPostgresOn(data.toFile(), "/bin/postgres -D " + here)).isTrue(),
                () -> assertThat(LeftServer.isPostgresOn(data.toFile(), "/bin/postgres -D /another/data")).isFalse(),
                () -> assertThat(LeftServer.isPostgresOn(data.toFile(), "java -cp " + here)).isFalse(),
                () -> assertThat(LeftServer.isPostgresOn(data.toFile(), "")).isFalse());
    }

    @Test
    void theProcessIsReadFromTheFilesFirstLine(@TempDir final Path data) throws IOException {
        assertAll(
                () -> assertThat(LeftServer.processIn(pidFile(data, "4242"))).isEqualTo("4242"),
                () -> assertThat(LeftServer.processIn(pidFile(data, "-1"))).isNull(),
                () -> assertThat(LeftServer.processIn(pidFile(data, ""))).isNull(),
                () -> assertThat(LeftServer.processIn(data.resolve("missing.pid").toFile())).isNull());
    }

    @Test
    void aRunningProcessThatIsNotPostgresIsLeftAlone(@TempDir final Path data)
            throws IOException, InterruptedException {
        final String self = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];

        assertThat(LeftServer.stopped(pidFile(data, self))).isFalse();
    }
}
