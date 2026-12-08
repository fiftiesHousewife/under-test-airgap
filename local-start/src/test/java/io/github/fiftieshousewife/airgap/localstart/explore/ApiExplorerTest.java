package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer finds the API document an application serves and calls each operation it describes, with the
// settings' headers on every request, never written in its log: the body as JSON, made from the schema; a path's value
// from what an earlier answer held, so a client is found only once one was created; a DELETE last; and each behaviour
// kept by the operation's address, so a replay sends it as the document says.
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
}
