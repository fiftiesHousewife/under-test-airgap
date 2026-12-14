package io.github.fiftieshousewife.airgap.localstart.explore.lending.payments;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The record of each request the payments and receipts serve, written as received before the request is acted on,
// then given its result and status and read back by its id, as an application that keeps every command it serves
// does. The record of the SQL holds no generated key for its INSERT, as for an application whose framework reads the
// key its own way
final class RequestLog {

    private static final String INSERT = "INSERT INTO m_request_log (action, reference, status) VALUES (?, ?, ?)";
    private static final String READ = "SELECT * FROM m_request_log WHERE id = ?";
    private static final String RESULT = "UPDATE m_request_log SET result = ?, status = ? WHERE id = ?";
    private static final String RECEIVED = "RECEIVED";
    private static final String DONE = "DONE";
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
        row.put("status", RECEIVED);
        final long id = tables.insert("m_request_log", row);
        record.update(INSERT, Arrays.asList(action, row.get("reference"), RECEIVED), 1);
        return id;
    }

    // The request's record given its result and status, then read back by its id
    void saved(final long id, final String result) throws SQLException, IOException {
        final List<Object> values = Arrays.asList(result, DONE, id);
        record.update(RESULT, values, tables.update(RESULT, values));
        record.query(READ, List.of(id), tables.query(READ, "m_request_log", id));
    }
}
