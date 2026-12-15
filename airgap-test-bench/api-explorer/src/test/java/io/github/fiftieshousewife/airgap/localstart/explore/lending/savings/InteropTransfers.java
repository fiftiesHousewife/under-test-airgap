package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

// Transfers from a savings account, found by its external id, in the currency of the amount, with a fee in a currency
// of its own: each currency is looked up by its code, and the one found used unchecked, so a code no row holds is a
// NullPointerException naming the local the lookup was kept in, and a bare 500, as an application that trusts its
// lookups does. The amount's currency and the fee's must be the same
public final class InteropTransfers {

    private static final String ACCOUNT = "SELECT * FROM m_savings_account WHERE external_id = ?";
    private static final String INSERT = "INSERT INTO m_interop_transfer (account_id, currency) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;
    private final Currencies currencies;

    InteropTransfers(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
        this.currencies = new Currencies(tables, record);
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new InteropTransfers(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("accountId") == null) {
            return Response.mandatory("accountId");
        }
        try {
            final List<Map<String, Object>> accounts = found(ACCOUNT, "m_savings_account", body.get("accountId"));
            return accounts.isEmpty() ? Response.missing("Savings account", body.get("accountId"))
                    : transferred(accounts.get(0).get("m_savings_account.id"), body);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response transferred(final Object account, final Map<?, ?> body) throws IOException, SQLException {
        final Map<String, Object> requestCurrency = currencies.of(body.get("amount"));
        final Map<String, Object> feeCurrency = currencies.of(body.get("fspFee"));
        if (!requestCurrency.get(Currencies.CODE).equals(feeCurrency.get(Currencies.CODE))) {
            return Response.ruleBroken("The fee's currency is not the amount's");
        }
        final long id = tables.insert("m_interop_transfer", Map.of("account_id", account, "currency",
                requestCurrency.get(Currencies.CODE)));
        record.insert(INSERT, List.of(account, requestCurrency.get(Currencies.CODE)), id);
        return Response.ok(id);
    }

    private List<Map<String, Object>> found(final String sql, final String table, final Object value)
            throws IOException, SQLException {
        final List<Map<String, Object>> rows = tables.query(sql, table, value);
        record.query(sql, List.of(String.valueOf(value)), rows);
        return rows;
    }
}
