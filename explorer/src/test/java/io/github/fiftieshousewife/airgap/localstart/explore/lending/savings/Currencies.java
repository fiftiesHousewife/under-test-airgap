package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

// The currency of a money object in a body, looked up by its code as an application that trusts its lookups reads
// one: the row found, or null where no row holds the code, for the caller to use unchecked
final class Currencies {

    static final String CODE = "m_currency.code";
    private static final String BY_CODE = "SELECT * FROM m_currency WHERE code = ?";
    private final LendingTables tables;
    private final LendingRecord record;

    Currencies(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Map<String, Object> of(final Object money) throws IOException, SQLException {
        final Object code = money instanceof Map ? ((Map<?, ?>) money).get("currency") : null;
        final List<Map<String, Object>> rows = tables.query(BY_CODE, "m_currency", code);
        record.query(BY_CODE, List.of(String.valueOf(code)), rows);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
