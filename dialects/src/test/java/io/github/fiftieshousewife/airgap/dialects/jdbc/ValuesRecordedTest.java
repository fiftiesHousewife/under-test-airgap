package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.recorded.BoundValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// To a listener that records values, a stand-in tells each statement's run with the values bound to it, by position
// and type, and the rows it changed; and each result, once read to its end or closed, with the rows the application
// moved to and the values it read, each by its table and column. A listener that doesn't record values is told none.
class ValuesRecordedTest {

    private static final String INSERT = "INSERT INTO client (id, name) VALUES (?, ?)";

    @Test
    void tellsAnInsertWithItsValuesByTypeAndTheRowsItChanged() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        try (Connection standIn = connected(recording, "inserting");
                PreparedStatement insert = standIn.prepareStatement(INSERT)) {
            insert.setLong(1, 7919L);
            insert.setString(2, "Ada");
            insert.executeUpdate();
        }
        assertThat(recording.executions).containsExactly(Execution.builder().sql(INSERT).how("executeUpdate")
                .values(List.of(new BoundValue(1, "Long", "7919"), new BoundValue(2, "String", "Ada")))
                .updated(1).build());
    }

    @Test
    void tellsALookupThatFoundNoRowAsReadWholeWithNone() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        try (Connection standIn = connected(recording, "looking");
                PreparedStatement lookup = standIn.prepareStatement("SELECT name FROM client WHERE id = ?")) {
            lookup.setLong(1, 104_729L);
            try (ResultSet found = lookup.executeQuery()) {
                found.next();
            }
        }
        assertThat(recording.reads).containsExactly(ResultRead.builder().sql("SELECT name FROM client WHERE id = ?")
                .made("executeQuery").rows(0).whole(true).values(List.of()).build());
    }

    @Test
    void tellsAValueReadByPositionByItsTableAndColumn() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        try (Connection standIn = connected(recording, "reading")) {
            insertAda(standIn);
            try (Statement select = standIn.createStatement();
                    ResultSet found = select.executeQuery("SELECT name FROM client")) {
                found.next();
                found.getString(1);
            }
        }
        final ResultRead read = recording.reads.get(0);
        assertAll(
                () -> assertThat(read.getValues().get(0).getColumn()).isEqualToIgnoringCase("client.name"),
                () -> assertThat(read.getValues().get(0).getValue()).isEqualTo("Ada"),
                () -> assertThat(read.getRows()).isOne(),
                () -> assertThat(read.isWhole()).isFalse());
    }

    @Test
    void tellsEachSetOfABatchAndANullByItsPosition() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        try (Connection standIn = connected(recording, "batching");
                PreparedStatement insert = standIn.prepareStatement(INSERT)) {
            insert.setLong(1, 1L);
            insert.setNull(2, Types.VARCHAR);
            insert.addBatch();
            insert.setLong(1, 2L);
            insert.addBatch();
            insert.executeBatch();
        }
        assertThat(recording.executions).extracting(Execution::getValues).containsExactly(
                List.of(new BoundValue(1, "Long", "1"), new BoundValue(2, null, null)),
                List.of(new BoundValue(1, "Long", "2"), new BoundValue(2, null, null)));
    }

    @Test
    void tellsNoValuesToAListenerThatDoesNotRecordThem() throws Exception {
        final RecordingListener recording = new RecordingListener(false);
        try (Connection standIn = connected(recording, "unrecorded")) {
            insertAda(standIn);
            try (Statement select = standIn.createStatement();
                    ResultSet found = select.executeQuery("SELECT name FROM client")) {
                found.next();
                found.getString(1);
            }
        }
        assertThat(recording.executions.size() + recording.reads.size()).isZero();
    }

    private static Connection connected(final StatementListener listener, final String name) throws Exception {
        final Connection standIn = (Connection) new H2StandIns(ValuesRecordedTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).listeningTo(listener).connect(name, new Properties());
        try (Statement create = standIn.createStatement()) {
            create.execute("CREATE TABLE client (id BIGINT PRIMARY KEY, name VARCHAR(20))");
        }
        return standIn;
    }

    private static void insertAda(final Connection standIn) throws SQLException {
        try (PreparedStatement insert = standIn.prepareStatement(INSERT)) {
            insert.setLong(1, 7919L);
            insert.setString(2, "Ada");
            insert.executeUpdate();
        }
    }
}
