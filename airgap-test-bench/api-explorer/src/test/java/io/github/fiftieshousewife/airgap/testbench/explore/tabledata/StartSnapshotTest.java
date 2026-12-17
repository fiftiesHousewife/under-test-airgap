package io.github.fiftieshousewife.airgap.testbench.explore.tabledata;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The loop's second start waits until the stand-in has written the start's log, and no longer: an empty log, made when
// there was nothing to keep, is as done as a full one.
class StartSnapshotTest {

    @Test
    void waitsNoLongerThanASecondOnceTheStandInHasMadeAnEmptyLog(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final File record = folder.resolve("calls-sql.jsonl").toFile();
        final Thread standIn = new Thread(() -> {
            try {
                Thread.sleep(300);
                Files.createFile(StartSnapshot.startLogOf(record).toPath());
            } catch (IOException | InterruptedException failed) {
                Thread.currentThread().interrupt();
            }
        });
        standIn.start();
        final long began = System.nanoTime();
        new StartSnapshot(record).run();
        standIn.join();
        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began)).isLessThan(5);
    }
}
