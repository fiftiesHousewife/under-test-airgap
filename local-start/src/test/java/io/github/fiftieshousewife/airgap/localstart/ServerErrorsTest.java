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
// start, with why, from that start's summary; none from an earlier start when the last replayed approved behaviours,
// ended before its summary, or there is no log.
class ServerErrorsTest {

    private static String said(final Path folder, final String... lines) throws IOException {
        Files.createDirectories(folder);
        Files.write(folder.resolve("explore.jsonl"), Arrays.asList(lines), StandardCharsets.UTF_8);
        return ServerErrors.in(folder.resolve("calls.jsonl").toFile());
    }

    @Test
    void namesEachServerErrorOfTheLastStartsSummary(@TempDir final Path folder) throws IOException {
        assertThat(said(folder, "{\"summary\":{\"server_errors\":[\"GET /old.jsp: earlier\"]}}",
                "{\"method\":\"GET\",\"path\":\"/a.jsp\",\"fields\":[],\"status\":500,\"ended_at\":\"/a.jsp\","
                        + "\"new_statements\":0}",
                "{\"summary\":{\"server_errors\":[\"GET /a.jsp: with every field at its best value\"]}}"))
                .contains("server error (5xx)", "\n  GET /a.jsp: with every field").doesNotContain("old.jsp");
    }

    @Test
    void namesNoneWhenTheLastStartReplayedOrEndedBeforeItsSummary(@TempDir final Path folder) throws IOException {
        final String earlier = "{\"summary\":{\"server_errors\":[\"GET /old.jsp: earlier\"]}}";
        assertAll(
                () -> assertThat(said(folder.resolve("replayed"), earlier,
                        "{\"replay\":{\"replayed\":1,\"as_approved\":1,\"differed\":[]}}")).isEmpty(),
                () -> assertThat(said(folder.resolve("unfinished"), earlier, "{\"method\":\"GET\",\"path\":\"/b.jsp\","
                        + "\"fields\":[],\"status\":200,\"ended_at\":\"/b.jsp\",\"new_statements\":0}")).isEmpty(),
                () -> assertThat(ServerErrors.in(folder.resolve("none/calls.jsonl").toFile())).isEmpty());
    }
}
