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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// In a test bench run, each time a statement runs is a line of its own after its shape's, a statement dropped none; in
// any other run, a shape is written once and nothing more.
class RanStatementsTest {

    // A statement line's id
    private static final class StatementId {

        private static final Pattern ID = Pattern.compile("\"id\":\"([0-9a-f]{16})\"");

        private StatementId() {
        }

        static String of(final String line) {
            final Matcher id = ID.matcher(line);
            return id.find() ? id.group(1) : "";
        }
    }

    private static List<String> recorded(final Path folder, final String run) throws IOException {
        final File file = folder.resolve("calls-sql.jsonl").toFile();
        final SqlFile sql = new SqlFile(file, run, Collections.singletonList("io.github.fiftieshousewife."));
        RanStatements.noted(sql, sql.sent("postgresql", "SELECT a FROM t WHERE b = 1", "executeQuery"));
        RanStatements.noted(sql, sql.sent("postgresql", "SELECT a FROM t WHERE b = 2", "executeQuery"));
        RanStatements.noted(sql, sql.sent("postgresql", "SELECT 'never closed", "executeQuery"));
        return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
    }

    @Test
    void writesALineEachTimeAStatementRunsInATestBench(@TempDir final Path folder) throws IOException {
        final List<String> lines = recorded(folder, "test-bench");
        final String ran = "{\"line\":\"ran\",\"id\":\"" + StatementId.of(lines.get(0)) + "\",\"thread\":\""
                + Thread.currentThread().getName() + "\",\"caller\":";
        assertAll(
                () -> assertThat(lines).hasSize(4).element(3).asString().contains("\"line\":\"dropped\""),
                () -> assertThat(lines.subList(1, 3)).allMatch(line -> line.startsWith(ran)));
    }

    @Test
    void namesTheCodeThatRanEachStatementOfOneShape(@TempDir final Path folder) throws IOException {
        final List<String> lines = recorded(folder, "test-bench");
        assertAll(
                () -> assertThat(lines.get(1)).contains("RanStatementsTest.recorded(RanStatementsTest.java:"),
                () -> assertThat(lines.get(1)).isNotEqualTo(lines.get(2)));
    }

    @Test
    void writesNoneInAnyOtherRun(@TempDir final Path folder) throws IOException {
        assertThat(recorded(folder, "test")).noneMatch(line -> line.contains("\"ran\""));
    }

    @Test
    void marksAStatementRunWhileTheThreadServesARequest(@TempDir final Path folder) throws IOException {
        ServingThreads.entered();
        try {
            assertThat(recorded(folder, "test-bench").get(1)).endsWith(",\"request\":true}");
        } finally {
            ServingThreads.left();
        }
    }
}
