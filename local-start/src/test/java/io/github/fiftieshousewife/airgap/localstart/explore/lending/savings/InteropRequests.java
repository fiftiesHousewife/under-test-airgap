package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Requests for a payment from a savings account, found by its external id: one the account's state doesn't allow
// transactions in is a 403 that names no field, as the account must be active. Activating it takes the account's
// own commands, approve and then activate. A note the document leaves out is required after the account is read
public final class InteropRequests {

    private static final String SELECT = "SELECT * FROM m_savings_account WHERE external_id = ?";
    private static final String INSERT = "INSERT INTO m_interop_request (account_id) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    InteropRequests(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new InteropRequests(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object account = body.get("accountId");
        if (account == null) {
            return Response.mandatory("accountId");
        }
        try {
            final List<Map<String, Object>> found = tables.query(SELECT, "m_savings_account", account);
            record.query(SELECT, List.of(String.valueOf(account)), found);
            return found.isEmpty() ? Response.missing("Savings account", account)
                    : fromActive(account, found.get(0), body.get("note"));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response fromActive(final Object account, final Map<String, Object> found, final Object note)
            throws SQLException, IOException {
        if (!Integer.valueOf(SavingsAccounts.ACTIVE).equals(found.get("m_savings_account.status_enum"))) {
            return Response.ruleBroken(String.format(Locale.ROOT, "Transaction not allowed on account %s", account));
        }
        if (note == null) {
            return Response.mandatory("note");
        }
        return made(found.get("m_savings_account.id"));
    }

    private Response made(final Object account) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("account_id", account);
        final long id = tables.insert("m_interop_request", row);
        record.insert(INSERT, List.of(account), id);
        return Response.ok(id);
    }
}
