package io.github.fiftieshousewife.airgap.dialects.probes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;

// What H2's SQL Server mode does with Transact-SQL's everyday SQL on its own, before any rule of ours: what it reads,
// and what it refuses, so needs a rule. Sybase has no mode of its own; it starts from this one.
class SqlServerModeProbe {

    @Test
    void readsSqlServersEverydaySql() throws SQLException {
        try (Connection server = Probe.connect("MSSQLServer")) {
            Probe.run(server, "CREATE TABLE books (id INT IDENTITY, title NVARCHAR(20))");
            Probe.run(server, "INSERT INTO books (title) VALUES (N'dune')");
            assertAll(
                    () -> assertThat(Probe.answer(server, "SELECT TOP 1 [TITLE] FROM [BOOKS]")).isEqualTo("dune"),
                    () -> assertThat(Probe.answer(server, "SELECT SCOPE_IDENTITY()")).isEqualTo("1"),
                    () -> assertThat(Probe.answer(server, "SELECT 'a' + 'b'")).isEqualTo("ab"),
                    () -> assertThat(Probe.answer(server, "SELECT ISNULL(NULL, 'x')")).isEqualTo("x"),
                    () -> assertThat(Probe.answer(server, "SELECT LEN('ab')")).isEqualTo("2"),
                    () -> assertThat(Probe.answer(server, "SELECT CHARINDEX('b', 'abc')")).isEqualTo("2"),
                    () -> assertThat(Probe.answer(server, "SELECT title FROM books WITH (NOLOCK)")).isEqualTo("dune"),
                    () -> assertThat(Probe.answer(server, "SELECT title FROM books ORDER BY id"
                            + " OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY")).isEqualTo("dune"));
        }
    }

    // SQL Server's brackets only quote a name; its usual collation still finds it in any case. H2's are quoted names,
    // so a table made as [books] isn't found as books: a rule's work
    @Test
    void readsBracketedNamesAsCaseSensitiveUnlikeSqlServer() throws SQLException {
        try (Connection server = Probe.connect("MSSQLServer")) {
            Probe.run(server, "CREATE TABLE [books] ([id] INT)");
            assertAll(
                    () -> assertThat(Probe.refusal(server, "INSERT INTO books VALUES (1)")).isEqualTo(42103),
                    () -> assertThat(Probe.refusal(server, "INSERT INTO [books] VALUES (1)")).isZero());
        }
    }

    @Test
    void refusesWhatNeedsARule() throws SQLException {
        try (Connection server = Probe.connect("MSSQLServer")) {
            Probe.run(server, "CREATE TABLE books (id INT)");
            assertAll(
                    () -> assertThat(Probe.refusal(server, "SELECT id FROM books LIMIT 1")).isNotZero(),
                    () -> assertThat(Probe.refusal(server, "SELECT DATEPART(year, GETDATE())")).isNotZero(),
                    () -> assertThat(Probe.refusal(server, "SELECT STUFF('abc', 1, 1, 'x')")).isNotZero(),
                    () -> assertThat(Probe.refusal(server, "SELECT CONVERT(VARCHAR(10), GETDATE(), 112)"))
                            .isNotZero());
        }
    }
}
