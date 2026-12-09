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
// is written once for each error; a dialect with no lexer drops its statements; a statement seen before is known as it
// was, kept or dropped; no more than the limit of shapes is written; a column read by name is written
// once for each statement and getter; a placeholder's setter once for each statement, position and setter. A call to a
// stored procedure names the procedure, whether it is a function's, and each argument's parameter where EXEC names it.
class SqlFileTest {

    @Test
    void writesEachShapeOnceWithNoValues(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.singletonList("io.github.fiftieshousewife."));
        final String id = sql.sent("postgresql", "SELECT a FROM t WHERE b = 'secret'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'other'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'secret'", "executeQuery");
        sql.sent("postgresql", "SELECT a FROM t WHERE b = 'never closed", "executeQuery");
        sql.sent("db2", "SELECT 1 FROM sysibm.sysdummy1", "executeQuery");
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines).hasSize(3),
                () -> assertThat(String.join("\n", lines)).doesNotContain("secret", "other", "never closed"),
                () -> assertThat(lines.get(0)).contains("\"line\":\"statement\"", "\"id\":\"" + id + "\"",
                        "\"sql\":\"SELECT a FROM t WHERE b = ?\"", "\"dialect\":\"postgresql\"",
                        "\"how\":\"executeQuery\"", "\"placeholders\":[\"string\"]", "\"via\":\"jdbc\"",
                        "\"caller\":\"io.github.fiftieshousewife.airgap.agent.jdbc.SqlFileTest.", "\"run\":\"test\""),
                () -> assertThat(lines.get(1)).contains("\"line\":\"dropped\"", "\"why\":\"unlexable\""),
                () -> assertThat(lines.get(2)).contains("\"line\":\"dropped\"", "\"why\":\"no-lexer\"",
                        "\"dialect\":\"db2\""));
    }

    @Test
    void namesTheProcedureACallIsTo(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.<String>emptyList());
        sql.sent("oracle", "{? = call billing.balance(?, 'open')}", "prepareCall");
        sql.sent("sqlserver", "EXEC dbo.post_invoice 7, @note = ?", "prepareStatement");
        sql.sent("oracle", "BEGIN ctx.set_context('MODULE', ?); ctx.set_client(?, ?); END;", "prepareStatement");
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines.get(0)).contains("\"placeholders\":[\"param\",\"param\",\"string\"]",
                        "\"procedure\":\"billing.balance\",\"function\":true,\"argument_names\":[\"\",\"\"]"),
                () -> assertThat(lines.get(1)).contains("\"procedure\":\"dbo.post_invoice\","
                        + "\"argument_names\":[\"\",\"@note\"]").doesNotContain("function"),
                () -> assertThat(lines.get(2))
                        .contains("\"calls\":[{\"procedure\":\"ctx.set_context\",\"arguments\":2},"
                                + "{\"procedure\":\"ctx.set_client\",\"arguments\":2}]")
                        .doesNotContain("argument_names"));
    }

    @Test
    void writesEachRejectionFailureColumnAndSetterOnce(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.<String>emptyList());
        for (int twice = 0; twice < 2; twice++) {
            sql.rejected("0123456789abcdef", 42102, "rejected");
            sql.rejected("0123456789abcdef", 22004, "failed");
            sql.rejected(null, 42102, "rejected");
            sql.column("0123456789abcdef", "b", "getString");
            sql.bound("0123456789abcdef", 1, "setInt");
        }
        assertThat(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)).containsExactly(
                "{\"line\":\"rejected\",\"id\":\"0123456789abcdef\",\"code\":42102}",
                "{\"line\":\"failed\",\"id\":\"0123456789abcdef\",\"code\":22004}",
                "{\"line\":\"column\",\"id\":\"0123456789abcdef\",\"column\":\"b\",\"read_as\":\"getString\"}",
                "{\"line\":\"bound\",\"id\":\"0123456789abcdef\",\"position\":1,\"set_as\":\"setInt\"}");
    }

    @Test
    void stopsWritingShapesAtTheLimit(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, "test", Collections.<String>emptyList());
        for (int each = 0; each <= SqlFile.SHAPES + 1; each++) {
            sql.sent("h2", "SELECT c" + each + " FROM t", "execute");
        }
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines).hasSize(SqlFile.SHAPES + 1),
                () -> assertThat(lines.get(SqlFile.SHAPES))
                        .isEqualTo("{\"line\":\"limit\",\"shapes\":" + SqlFile.SHAPES + "}"));
    }

    @Test
    void knowsAStatementSeenBeforeAsItWasFirstKnown(@TempDir final Path folder) {
        final SqlFile sql = new SqlFile(folder.resolve("calls-sql.jsonl").toFile(), "test",
                Collections.<String>emptyList());
        final String first = sql.sent("postgresql", "SELECT a FROM t WHERE b = 'x'", "executeQuery");
        assertAll(
                () -> assertThat(sql.sent("postgresql", "SELECT a FROM t WHERE b = 'x'", "executeQuery"))
                        .isEqualTo(first).isNotEmpty(),
                () -> assertThat(sql.sent("postgresql", "SELECT 'never closed", "execute")).isNull(),
                () -> assertThat(sql.sent("postgresql", "SELECT 'never closed", "execute")).as("dropped again")
                        .isNull());
    }
}
