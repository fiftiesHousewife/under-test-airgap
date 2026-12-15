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

/** The segment a killed Postgres server left is found from its postmaster.pid, and only when its process is gone. */
class LeftSegmentTest {

    private static final String GONE_PROCESS = "2147483646";

    private static File pidFile(final Path folder, final String name, final String process) throws IOException {
        final String text = process + "\n/data\n1700000000\n5432\n\nlocalhost\n  5432001     65536\nready\n";
        return Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8)).toFile();
    }

    @Test
    void namesTheSegmentOfAServerThatIsGoneAndNothingOtherwise(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String self = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
        assertAll(
                () -> assertThat(LeftSegment.segmentOf(pidFile(folder, "gone.pid", GONE_PROCESS))).isEqualTo("65536"),
                () -> assertThat(LeftSegment.segmentOf(pidFile(folder, "running.pid", self))).isNull(),
                () -> assertThat(LeftSegment.segmentOf(pidFile(folder, "odd.pid", "not-a-process"))).isNull(),
                () -> assertThat(LeftSegment.segmentOf(folder.resolve("missing.pid").toFile())).isNull());
    }
}
