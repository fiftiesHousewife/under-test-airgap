package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each distinct statement's shape is written once, with no value it held, the code that sent it and how; statements
// that differ only in their values are one; a statement that can't be shaped is dropped, with only why; a rejection
// is written once for each error; a dialect with no lexer drops its statements; a column read by name is written
// once for each statement and getter; a placeholder's setter once for each statement, position and setter.
class SqlFileTest {

    @Test
    void writesEachShapeOnceWithNoValues(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.singletonList("io.github.fiftieshousewife."));
        final String id = sql.sent("postgresql", "SELECT a FROM t WHERE b = 'secret'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'other'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'secret'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'never closed", "executeQuery");
        sql.sent("oracle", "SELECT 1 FROM dual", "executeQuery");
        sql.rejected(id, 42102);
        sql.rejected(id, 42102);
        sql.rejected(null, 42102);
        sql.column(id, "b", "getString");
        sql.column(id, "b", "getString");
        sql.bound(id, 1, "setInt");
        sql.bound(id, 1, "setInt");
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines).hasSize(6),
                () -> assertThat(String.join("\n", lines)).doesNotContain("secret", "other", "never closed"),
                () -> assertThat(lines.get(0)).contains("\"line\":\"statement\"", "\"id\":\"" + id + "\"",
                        "\"sql\":\"SELECT a FROM t WHERE b = ?\"", "\"dialect\":\"postgresql\"",
                        "\"how\":\"executeQuery\"", "\"placeholders\":[\"string\"]", "\"via\":\"jdbc\"",
                        "\"caller\":\"io.github.fiftieshousewife.airgap.agent.jdbc.SqlFileTest.", "\"run\":\"test\""),
                () -> assertThat(lines.get(1)).contains("\"line\":\"dropped\"", "\"why\":\"unlexable\""),
                () -> assertThat(lines.get(2)).contains("\"line\":\"dropped\"", "\"why\":\"no-lexer\"",
                        "\"dialect\":\"oracle\""),
                () -> assertThat(lines.get(3))
                        .isEqualTo("{\"line\":\"rejected\",\"id\":\"" + id + "\",\"code\":42102}"),
                () -> assertThat(lines.get(4)).isEqualTo("{\"line\":\"column\",\"id\":\"" + id
                        + "\",\"column\":\"b\",\"read_as\":\"getString\"}"),
                () -> assertThat(lines.get(5)).isEqualTo("{\"line\":\"bound\",\"id\":\"" + id
                        + "\",\"position\":1,\"set_as\":\"setInt\"}"));
    }

    @Test
    void stopsWritingShapesAtTheLimit(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.<String>emptyList());
        for (int each = 0; each <= SqlFile.SHAPES + 1; each++) {
            sql.sent("h2", "SELECT c" + each + " FROM t", "execute");
        }
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        assertThat(lines.subList(lines.size() - 1, lines.size()))
                .containsExactly("{\"line\":\"limit\",\"shapes\":" + SqlFile.SHAPES + "}");
    }
}
