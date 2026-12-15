package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Savings accounts imported, as an application that saves the account before it checks the request and reads it back
// by its new id: a request lacking the opening balance fails after the account is saved, which the savings accounts'
// own commands could move, as it is a row of their table
public final class SavingsImports {

    private static final String INSERT = "INSERT INTO m_savings_account (external_id, status_enum) VALUES (?, ?)";
    private static final String SELECT = "SELECT * FROM m_savings_account WHERE id = ?";
    private final LendingTables tables;
    private final LendingRecord record;

    SavingsImports(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new SavingsImports(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        try {
            final long id = saved();
            final List<Map<String, Object>> found = tables.query(SELECT, "m_savings_account", id);
            record.query(SELECT, Collections.singletonList(String.valueOf(id)), found);
            return body.get("openingBalance") == null ? Response.mandatory("openingBalance") : Response.ok(id);
        } catch (SQLException unsaved) {
            throw new IOException(unsaved);
        }
    }

    private long saved() throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("external_id", null);
        row.put("status_enum", SavingsAccounts.SUBMITTED);
        final long id = tables.insert("m_savings_account", row);
        record.insert(INSERT, Arrays.asList(null, SavingsAccounts.SUBMITTED), id);
        return id;
    }
}
