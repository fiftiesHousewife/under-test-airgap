package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// When the loop ends, it names each route the explorer's requests were answered with a server error for in the last
// start, with why, since a page that fails is one whose SQL the start never sends; none from an earlier start when the
// last replayed approved behaviours.
class ServerErrorsTest {

    @Test
    void namesEachServerErrorOfTheLastStartsExploring(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("explore.jsonl"), Arrays.asList(
                "{\"method\":\"GET\",\"path\":\"/a.jsp\",\"fields\":[],\"status\":500,\"ended_at\":\"/a.jsp\","
                        + "\"new_statements\":0}",
                "{\"summary\":{\"server_errors\":[\"GET /old.jsp: earlier\"]}}",
                "{\"summary\":{\"server_errors\":[\"GET /a.jsp: with every field at its best value\"]}}"),
                StandardCharsets.UTF_8);
        final String said = ServerErrors.in(folder.resolve("calls.jsonl").toFile());
        final Path replayed = Files.createDirectories(folder.resolve("replayed"));
        Files.write(replayed.resolve("explore.jsonl"), Arrays.asList(
                "{\"summary\":{\"server_errors\":[\"GET /old.jsp: earlier\"]}}",
                "{\"replay\":{\"replayed\":1,\"as_approved\":1,\"differed\":[]}}"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(said).contains("server error (5xx)", "\n  GET /a.jsp: with every field")
                        .doesNotContain("old.jsp"),
                () -> assertThat(ServerErrors.in(folder.resolve("none/calls.jsonl").toFile())).isEmpty(),
                () -> assertThat(ServerErrors.in(replayed.resolve("calls.jsonl").toFile())).isEmpty());
    }
}
