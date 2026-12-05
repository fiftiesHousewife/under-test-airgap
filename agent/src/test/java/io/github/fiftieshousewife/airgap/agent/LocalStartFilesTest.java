package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlFile;
import io.github.fiftieshousewife.airgap.agent.routes.Route;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The files kept beside a local start's report are named <report>-<kind>.jsonl, and only in a local start. Every kind
// of line the SQL record holds (a statement, one dropped, a rejection, a failure, a column read) matches
// schema/airgap-sql.schema.json, and a route's line, with every field and with none it may leave out, matches
// schema/airgap-routes.schema.json.
class LocalStartFilesTest {

    @Test
    void eachKindOfLineMatchesTheSchema(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.<String>emptyList());
        final String id = sql.sent("postgresql", "SELECT * FROM t WHERE d > DATE '2024-01-01' AND id = ?", "execute");
        sql.rejected(id, 42102, "rejected");
        sql.rejected(id, 22004, "failed");
        sql.column(id, "author", "getString");
        sql.sent("postgresql", "ALTER USER app IDENTIFIED BY secret", "execute");
        final ReportSchema schema = new ReportSchema("airgap.sqlSchema");
        assertThat(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8).stream()
                .flatMap(line -> schema.problems(line).stream().map(problem -> line + ": " + problem))
                .collect(Collectors.toList())).isEmpty();
    }

    @Test
    void aRoutesLineMatchesItsSchema() throws IOException {
        final ReportSchema schema = new ReportSchema("airgap.routesSchema");
        final Route full = Route.builder().framework("spring-mvc").method("POST").path("/orders/admin").field("id")
                .selector("action=cancel").handler("example.Orders.cancel").build();
        final Route bare = Route.builder().framework("spring-mvc").method("*").path("/legacy.do").build();
        assertThat(Stream.of(full, bare).flatMap(route -> schema.problems(route.line()).stream())
                .collect(Collectors.toList())).isEmpty();
    }

    @Test
    void namesTheFileBesideAnyReportOnlyInALocalStart(@TempDir final Path folder) {
        assertAll(
                () -> assertThat(LocalStartFiles.beside(folder.resolve("calls.jsonl"), "local-start", "routes"))
                        .hasName("calls-routes.jsonl"),
                () -> assertThat(LocalStartFiles.beside(folder.resolve("calls"), "local-start", "routes"))
                        .hasName("calls-routes.jsonl"),
                () -> assertThat(LocalStartFiles.beside(folder.resolve("calls.jsonl"), "application", "routes"))
                        .isNull(),
                () -> assertThat(LocalStartFiles.beside(folder.getRoot(), "local-start", "routes")).isNull());
    }
}
