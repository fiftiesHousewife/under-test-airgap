package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlFile;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Every kind of line the SQL record holds (a statement, one dropped, a rejection, a failure, a column read) matches
// schema/airgap-sql.schema.json.
class SqlLinesMatchSchemaTest {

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
}
