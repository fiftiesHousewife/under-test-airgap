package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.recorded.BoundValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

// Where a batch and a result end: a batch cleared is never told, and each set is told with its own count of rows; a
// result left open is told once when its statement closes or runs again, whatever the application asked of it
class ValuesRecordedEndsTest {

    private static final String INSERT = "INSERT INTO client (id, name) VALUES (?, ?)";
    private static final String SELECT = "SELECT name FROM client WHERE id = ?";

    @Test
    void tellsNoSetOfABatchClearedAndEachSetWithItsCount() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        try (Connection standIn = ValuesRecordedTest.connected(recording, "cleared");
                PreparedStatement insert = standIn.prepareStatement(INSERT)) {
            insert.setLong(1, 1L);
            insert.setString(2, "dropped");
            insert.addBatch();
            insert.clearBatch();
            insert.setLong(1, 2L);
            insert.setString(2, "kept");
            insert.addBatch();
            insert.executeBatch();
        }
        assertThat(recording.executions).containsExactly(Execution.builder().sql(INSERT).how("executeBatch")
                .values(List.of(new BoundValue(1, "Long", "2"), new BoundValue(2, "String", "kept"))).updated(1)
                .build());
    }

    @Test
    void tellsAResultLeftOpenOnceWhenItsStatementRunsAgainAndCloses() throws Exception {
        final RecordingListener recording = new RecordingListener(true);
        final List<Boolean> found = new ArrayList<>();
        try (Connection standIn = ValuesRecordedTest.connected(recording, "left");
                PreparedStatement lookup = standIn.prepareStatement(SELECT)) {
            lookup.setLong(1, 1L);
            lookup.execute();
            found.addAll(List.of(lookup.getResultSet().next(), lookup.getResultSet().next()));
            lookup.setLong(1, 2L);
            found.add(lookup.executeQuery().next());
        }
        final ResultRead read = ResultRead.builder().sql(SELECT).rows(0).whole(false).values(List.of()).build();
        assertAll(
                () -> assertThat(found).containsOnly(false),
                () -> assertThat(recording.reads).hasSize(2),
                () -> assertThat(recording.reads.get(0)).usingRecursiveComparison().ignoringFields("made", "whole")
                        .isEqualTo(read),
                () -> assertThat(recording.reads.get(1).getMade()).isEqualTo("executeQuery"));
    }
}
