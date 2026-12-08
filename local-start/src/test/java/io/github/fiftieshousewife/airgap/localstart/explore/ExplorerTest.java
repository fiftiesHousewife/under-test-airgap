package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer logs in with the values the settings give, reads the links and the addresses in scripts of the pages
// behind the login, gives a field a value an earlier answer held (an id a list returned), and so makes the application
// send each statement it can; presses a form's named button, but not its cancel; it never follows a link to avoid,
// logs field names, never values, and sums up each route answered with a server error, with why.
@Tag("slow")
@Tag("no-sandbox")
class ExplorerTest {

    @Test
    void logsInFollowsWhatPagesNameAndUsesWhatTheyAnswered(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        SmallApplication.explore(folder, null);
        final String statements = new String(Files.readAllBytes(record), StandardCharsets.UTF_8);
        final List<String> log = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(statements).contains("\"login\"", "\"index.jsp\"", "\"list.action\"",
                        "\"item.action-found\"", "\"group.action-created\"").doesNotContain("logout"),
                () -> assertThat(String.join("\n", log)).contains("\"fields\":[\"username\",\"password\"]")
                        .doesNotContain("secret"),
                () -> assertThat(log.get(log.size() - 1)).startsWith("{\"summary\":{\"routes\":")
                        .contains("\"statements\":9", "\"server_errors\":[\"GET /broken.action: with every field at"),
                () -> assertThat(String.join("\n", log)).contains("\"button\":\"create\"")
                        .doesNotContain("\"button\":\"cancel\""));
    }
}
