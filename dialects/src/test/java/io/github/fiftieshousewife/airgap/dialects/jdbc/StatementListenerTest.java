package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A stand-in tells its listener each statement as the application sent it, before the rules rewrite it, in the dialect
// it stands in for, and then how it ended: 0 if it ran, H2's error if H2 rejected it; and a statement prepared earlier
// that fails when run, as it was prepared, with H2's error. A stubbed call's rows, made on H2, are told as the call
// executed, so whatever making them sends comes between its started and ended.
class StatementListenerTest {

    // A listener that tells what it is told
    private static StatementListener telling(final List<String> told) {
        return new StatementListener() {
            @Override
            public int started(final String dialect, final String sql, final String how) {
                told.add(dialect + " " + how + ": " + sql);
                return told.size();
            }

            @Override
            public void ended(final int entered, final int errorCode) {
                told.add("ended " + entered + " with " + errorCode);
            }

            @Override
            public void failed(final String dialect, final String sql, final int errorCode) {
                told.add("failed when run with " + errorCode + ": " + sql);
            }
        };
    }

    @Test
    void tellsEachStatementAsSentAndHowItEnded() throws Exception {
        final List<String> told = new ArrayList<>();
        final StatementListener listener = telling(told);
        try (Connection standIn = (Connection) new H2StandIns(StatementListenerTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).listeningTo(listener).connect("listener", new Properties());
                Statement statement = standIn.createStatement()) {
            statement.execute("CREATE TABLE t (c VARCHAR(5))");
            statement.execute("CREATE INDEX CONCURRENTLY t_c ON t (c)");
            assertThatThrownBy(() -> statement.execute("SELECT nothing FROM nowhere")).isInstanceOf(SQLException.class);
        }
        assertThat(told).containsExactly(
                "postgresql execute: CREATE TABLE t (c VARCHAR(5))", "ended 1 with 0",
                "postgresql execute: CREATE INDEX CONCURRENTLY t_c ON t (c)", "ended 3 with 0",
                "postgresql execute: SELECT nothing FROM nowhere", "ended 5 with 42102");
    }

    @Test
    void tellsAPreparedStatementThatFailsWhenRun() throws Exception {
        final List<String> told = new ArrayList<>();
        try (Connection standIn = (Connection) new H2StandIns(StatementListenerTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).listeningTo(telling(told)).connect("failing", new Properties());
                Statement create = standIn.createStatement()) {
            create.execute("CREATE TABLE audit (stamp INTEGER)");
            failsThenRuns(standIn);
        }
        assertThat(told).containsExactly(
                "postgresql execute: CREATE TABLE audit (stamp INTEGER)", "ended 1 with 0",
                "postgresql prepareStatement: INSERT INTO audit VALUES (?)", "ended 3 with 0",
                "failed when run with 22004: INSERT INTO audit VALUES (?)");
    }

    // An insert H2 refuses for its value, then runs for another
    private static void failsThenRuns(final Connection standIn) throws SQLException {
        try (PreparedStatement insert = standIn.prepareStatement("INSERT INTO audit VALUES (?)")) {
            insert.setLong(1, 1_796_375_935_052L);
            assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            insert.setLong(1, 1L);
            insert.executeUpdate();
        }
    }

    @Test
    void tellsAStubbedCallsRowsAsTheCallExecuted(@TempDir final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), String.join("\n", "procedure\tjobs",
                "case", "rows\tjob_id\tvarchar(10)", "row\tIT_PROG").getBytes(StandardCharsets.UTF_8));
        final List<String> told = new ArrayList<>();
        try (Connection standIn = (Connection) new H2StandIns(StatementListenerTest.class.getClassLoader(),
                Dialect.named("oracle", null).withStubs(stubs.toFile())).listeningTo(telling(told))
                .connect("stubbed", new Properties());
                CallableStatement call = standIn.prepareCall("{call jobs}")) {
            call.execute();
        }
        assertThat(told).containsExactly("oracle prepareCall: {call jobs}", "ended 1 with 0",
                "oracle execute: {call jobs}", "ended 3 with 0");
    }
}
