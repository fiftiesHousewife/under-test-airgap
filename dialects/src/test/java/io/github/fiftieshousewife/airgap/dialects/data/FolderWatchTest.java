package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The work runs once the folder is made, on a thread of its own
class FolderWatchTest {

    @Test
    void runsTheWorkOnceTheFolderIsMade(@TempDir final Path folder) throws IOException, InterruptedException {
        final CountDownLatch ran = new CountDownLatch(1);
        FolderWatch.whenMade(folder.resolve("data").toFile(), ran::countDown);
        Files.createDirectories(folder.resolve("data"));
        assertThat(ran.await(10, TimeUnit.SECONDS)).isTrue();
    }
}
