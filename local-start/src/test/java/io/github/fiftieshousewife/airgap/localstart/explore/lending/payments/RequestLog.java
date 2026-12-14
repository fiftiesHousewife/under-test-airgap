package io.github.fiftieshousewife.airgap.localstart.explore.lending.payments;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The record of each request the payments and receipts serve, written before the request is acted on and given its
// result after, read back by its id first, as an application that keeps every command it serves does. The record of
// the SQL holds no generated key for its INSERT, as for an application whose framework reads the key its own way
final class RequestLog {

    private static final String INSERT = "INSERT INTO m_request_log (action, reference) VALUES (?, ?)";
    private static final String READ = "SELECT * FROM m_request_log WHERE id = ?";
    private static final String RESULT = "UPDATE m_request_log SET result = ? WHERE id = ?";
    private final LendingTables tables;
    private final LendingRecord record;

    RequestLog(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    long logged(final String action, final Object reference) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("action", action);
        row.put("reference", reference == null ? null : String.valueOf(reference));
        final long id = tables.insert("m_request_log", row);
        record.update(INSERT, Arrays.asList(action, row.get("reference")), 1);
        return id;
    }

    // The request's record read back by its id, then given its result
    void saved(final long id, final String result) throws SQLException, IOException {
        record.query(READ, List.of(id), tables.query(READ, "m_request_log", id));
        record.update(RESULT, Arrays.asList(result, id), tables.update(RESULT, Arrays.asList(result, id)));
    }
}
