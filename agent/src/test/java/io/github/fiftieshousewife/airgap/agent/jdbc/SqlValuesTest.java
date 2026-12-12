package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.recorded.BoundValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ReadValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// In a local start, each run of a statement on a stand-in is a line with the values bound to it and the rows it
// changed, and each result read a line with its rows and the values read; in any other run, neither. A statement that
// names a password has its values withheld, literals included, and a column that names one has no value. Each literal
// the shape made a placeholder is written with its value, by its place in the shape.
class SqlValuesTest {

    private static final String CLIENT_INSERT = "INSERT INTO client (id, name) VALUES (?, ?)";

    private static String last(final Path folder, final String run, final BiConsumer<SqlFile, String> written)
            throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, run, Collections.<String>emptyList());
        written.accept(sql, sql.sent("postgresql", CLIENT_INSERT, "prepareStatement"));
        final List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        return lines.get(lines.size() - 1);
    }

    private static Execution insert(final String sql) {
        return Execution.builder().sql(sql).how("executeUpdate").updated(1)
                .values(Arrays.asList(new BoundValue(1, "Long", "7919"), new BoundValue(2, null, null))).build();
    }

    @Test
    void writesARunsValuesByPositionAndTheRowsItChangedInALocalStart(@TempDir final Path folder) throws IOException {
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.executed(sql, id, insert(CLIENT_INSERT))))
                .contains("\"line\":\"values\"", "\"how\":\"executeUpdate\"", "\"updated\":1",
                        "\"values\":[{\"position\":1,\"type\":\"Long\",\"value\":\"7919\"},{\"position\":2}]");
    }

    @Test
    void writesAFailedRunsValuesWithItsErrorCodeAndNoCount(@TempDir final Path folder) throws IOException {
        final Execution failed = Execution.builder().sql(CLIENT_INSERT).how("executeUpdate").updated(-1).failed(23506)
                .values(Arrays.asList(new BoundValue(1, "Long", "7919"))).build();
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.executed(sql, id, failed)))
                .contains("\"failed\":23506", "\"value\":\"7919\"").doesNotContain("\"updated\"");
    }

    @Test
    void writesNoValuesInAnyOtherRun(@TempDir final Path folder) throws IOException {
        assertThat(last(folder, "test", (sql, id) -> SqlValues.executed(sql, id, insert(CLIENT_INSERT))))
                .doesNotContain("\"values\"");
    }

    @Test
    void withholdsTheValuesOfAStatementThatNamesAPassword(@TempDir final Path folder) throws IOException {
        final String update = "UPDATE app_user SET password = 'hunter2' WHERE id = ?";
        final Execution withLiteral = insert(update).toBuilder().literals(Arrays.asList("hunter2", null)).build();
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.executed(sql, id, withLiteral)))
                .contains("\"withheld\":true").doesNotContain("7919", "hunter2");
    }

    @Test
    void writesAResultsRowsAndEachValueButOneNamingAPassword(@TempDir final Path folder) throws IOException {
        final ResultRead read = ResultRead.builder().sql(CLIENT_INSERT).made("executeQuery").rows(1).whole(true)
                .values(Arrays.asList(new ReadValue("client.name", "String", "Ada"),
                        new ReadValue("client.password", "String", "hidden"))).build();
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.read(sql, id, read)))
                .contains("\"line\":\"rows\"", "\"rows\":1", "\"whole\":true", "\"value\":\"Ada\"")
                .doesNotContain("hidden");
    }

    @Test
    void withholdsAResultsValuesWhenItsStatementNamesASecretUnderAnotherLabel(@TempDir final Path folder)
            throws IOException {
        final ResultRead read = ResultRead.builder().sql("SELECT password AS credential_text FROM users WHERE id = ?")
                .made("executeQuery").rows(1).whole(true)
                .values(Arrays.asList(new ReadValue("users.word", "String", "hidden"))).build();
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.read(sql, id, read)))
                .contains("\"withheld\":true").doesNotContain("hidden");
    }

    @Test
    void writesEachLiteralsValueByItsPlaceInTheShape(@TempDir final Path folder) throws IOException {
        final Execution active = insert(CLIENT_INSERT).toBuilder().literals(Arrays.asList(null, "ACTIVE")).build();
        assertThat(last(folder, "local-start", (sql, id) -> SqlValues.executed(sql, id, active)))
                .contains("\"literals\":[{\"position\":2,\"value\":\"ACTIVE\"}]");
    }
}
