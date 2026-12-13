package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each create's end, with its tries, as a console line and a line of explore-results.jsonl
class CreateResultsTest {

    @Test
    void showsHowEachCreateEndedWithItsTries(@TempDir final Path folder) throws IOException {
        final List<String> rows = new ArrayList<>();
        results().write(folder.toFile(), new Progress() {
            @Override
            public void row(final String text) {
                rows.add(text);
            }
        });
        assertThat(rows).containsExactly(
                "  made     POST /loans                                2 tries  loans",
                "  stopped  POST /charges                              1 try    Charge type is closed",
                "  blocked  POST /payments                             0 tries  POST /loans");
    }

    @Test
    void writesHowEachCreateEndedAsALineOfJson(@TempDir final Path folder) throws IOException {
        results().write(folder.toFile(), Progress.NONE);
        assertThat(Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8)).containsExactly(
                "{\"create\":\"POST /loans\",\"ended\":\"made\",\"tries\":2,\"table\":\"loans\","
                        + "\"not_taken\":[\"groupId\"]}",
                "{\"create\":\"POST /charges\",\"ended\":\"stopped\",\"tries\":1,"
                        + "\"failure\":\"Charge  type\\u000ais closed\"}",
                "{\"create\":\"POST /payments\",\"ended\":\"blocked\",\"tries\":0,\"blocked_by\":\"POST /loans\"}");
    }

    private static CreateResults results() {
        final CreateResults results = new CreateResults();
        results.tried("POST /loans");
        results.tried("POST /loans");
        results.tried("POST /charges");
        final Map<String, Next> ended = new LinkedHashMap<>();
        ended.put("POST /loans", Next.made("loans").withNotTaken(Collections.singletonList(
                new NotTaken("groupId", "4", "The parameter groupId is not supported."))));
        ended.put("POST /charges", Next.stopped("Charge  type\nis closed"));
        ended.put("POST /payments", Next.blocked("POST /loans"));
        results.ended(ended);
        return results;
    }
}
