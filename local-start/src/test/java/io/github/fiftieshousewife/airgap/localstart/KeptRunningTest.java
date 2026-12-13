package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.starting.KeptRunning;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A start kept running runs neither the exercise nor the explorer: it writes running.json, saying where the
// application serves and where its SQL record is, and keeps the application running until the file is deleted
@Timeout(30)
class KeptRunningTest {

    @Test
    void writesWhereTheApplicationServesAndEndsOnceTheFileIsDeleted(@TempDir final Path folder)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        final Exerciser kept = Exercisers.builder().settings(LocalStartSettings.parse("{\"exercise\": [\"false\"],"
                + " \"explore\": {\"base\": \"http://127.0.0.1:8081/\"}}", folder.toFile())).root(folder.toFile())
                .folder(folder.toFile()).report(folder.resolve("calls.jsonl").toFile())
                .files(Collections.emptyList()).keptRunning(true).build().inTurn();
        final CompletableFuture<Void> running = CompletableFuture.runAsync(() -> run(kept));
        final Path file = folder.resolve(KeptRunning.FILE);
        while (!Files.isRegularFile(file)) {
            Thread.sleep(50);
        }
        final String written = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        final boolean endedBefore = running.isDone();
        Files.delete(file);
        running.get(10, TimeUnit.SECONDS);

        assertAll(
                () -> assertThat(written).contains("\"base\":\"http://127.0.0.1:8081/\"", "calls-sql.jsonl",
                        "\"headers\":{}"),
                () -> assertThat(endedBefore).as("ended before the file was deleted").isFalse(),
                () -> assertThat(folder.resolve("exercise.log")).doesNotExist());
    }

    private static void run(final Exerciser kept) {
        try {
            kept.run();
        } catch (IOException failed) {
            throw new IllegalStateException(failed);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
