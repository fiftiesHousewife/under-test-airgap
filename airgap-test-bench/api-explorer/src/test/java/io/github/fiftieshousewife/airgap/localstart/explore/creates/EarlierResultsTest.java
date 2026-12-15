package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The creates' results beside those the run before wrote: how many were made then and now, with their tries, and each
// create whose ending changed
class EarlierResultsTest {

    @Test
    void showsTheCountsThenAndNowAndEachCreateWhoseEndingChanged(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve(CreateResults.FILE);
        Files.write(file, Arrays.asList("{\"create\":\"POST /loans\",\"ended\":\"made\",\"tries\":4}",
                "{\"create\":\"POST /taxes\",\"ended\":\"made\",\"tries\":6}",
                "{\"create\":\"POST /funds\",\"ended\":\"stopped\",\"tries\":9}"), StandardCharsets.UTF_8);
        final Map<String, String> now = new LinkedHashMap<>();
        now.put("POST /loans", "succeeded");
        now.put("POST /taxes", "failed");
        now.put("POST /funds", "failed");

        assertThat(EarlierResults.in(file.toFile()).compared(now, 12)).containsExactly(
                "  the run before: 2 of 3 POST endpoints succeeded, from 19 requests; this run: 1 of 3 POST endpoints"
                        + " succeeded, from 12 requests",
                "  succeeded -> failed    POST /taxes");
    }

    @Test
    void showsNothingWhenNoRunWroteResultsBefore(@TempDir final Path folder) throws IOException {
        assertThat(EarlierResults.in(folder.resolve(CreateResults.FILE).toFile())
                .compared(Map.of("POST /loans", "succeeded"), 4)).isEmpty();
    }
}
