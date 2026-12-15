package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A mock create's INSERT of one row, recorded as the application's would be: with the key the database generated, or,
 * when the database blocks it, with the database's code, and a response holding only a plain message.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The API's own tables and record, shared on purpose")
public final class RecordedInserts {

    private final LendingTables tables;
    private final LendingRecord record;

    /**
     * @param tables the small lending API's tables
     * @param record where the SQL is recorded
     */
    public RecordedInserts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    /**
     * @param table the table the row goes in
     * @param sql the INSERT as the application sends it, its placeholders in the order of the row's columns
     * @param row the row's values, by column
     * @return the new row's key, or the database's failure
     * @throws IOException if the record can't be written
     */
    public Response insert(final String table, final String sql, final Map<String, Object> row) throws IOException {
        final List<Object> values = new ArrayList<>(row.values());
        try {
            final long id = tables.insert(table, row);
            record.insert(sql, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            record.failed(sql, values, unmade.getErrorCode());
            return Response.dataIntegrity(null);
        }
    }
}
