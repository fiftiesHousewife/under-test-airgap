package io.github.fiftieshousewife.airgap.testbench.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer finds the API document an application serves and calls each operation it describes, with the
// settings' headers on every request, never written in its log: the body as JSON, made from the schema; a path's value
// from what an earlier answer held, so a client is found only once one was created; a DELETE last; and each behaviour
// kept by the operation's address, so a replay sends it as the document says. No request is sent with a part of its
// path left in braces, whether the document declares the part on the path's item, through a $ref, or not at all.
@Tag("slow")
@Tag("no-sandbox")
class ApiExplorerTest {

    @Test
    void callsEachOperationTheApplicationsDocumentDescribes(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        SmallApi.explore(folder, null);
        final String statements = new String(Files.readAllBytes(record), StandardCharsets.UTF_8);
        final String log = new String(Files.readAllBytes(folder.resolve("explore.jsonl")), StandardCharsets.UTF_8);
        final String behaviours = new String(Files.readAllBytes(folder.resolve(Explorer.BEHAVIOURS)),
                StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(statements).contains("client-created", "client-found", "client-deleted"),
                () -> assertThat(statements.indexOf("client-found")).isLessThan(statements.indexOf("client-deleted")),
                () -> assertThat(log).contains("\"path\":\"/api/clients/{clientId}\"").doesNotContain("default"),
                () -> assertThat(behaviours).contains("/api/clients/{clientId}", "\"clientId\":\"7\"")
                        .doesNotContain("pageSize"));
    }

    @Test
    void replaysEachOperationAsTheDocumentSays(@TempDir final Path folder) throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        SmallApi.explore(folder, null);
        final Path approved = Files.copy(folder.resolve(Explorer.BEHAVIOURS), folder.resolve("approved.json"));
        Files.delete(record);
        SmallApi.explore(folder, approved.toFile());
        assertThat(new String(Files.readAllBytes(record), StandardCharsets.UTF_8))
                .contains("client-created", "client-found", "client-deleted");
    }

    @Test
    void sendsNoRequestWithAPathPartLeftInBraces(@TempDir final Path folder) throws IOException, InterruptedException {
        SmallApi.explore(folder, null);
        final List<String> endedAt = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8)
                .stream().map(line -> (Map<?, ?>) JsonText.parse(line)).filter(line -> line.containsKey("ended_at"))
                .map(line -> String.valueOf(line.get("ended_at"))).collect(Collectors.toList());
        assertThat(endedAt).isNotEmpty().contains("/api/clients/7").noneMatch(path -> path.contains("{")
                || path.toUpperCase(Locale.ROOT).contains("%7B"));
    }
}
