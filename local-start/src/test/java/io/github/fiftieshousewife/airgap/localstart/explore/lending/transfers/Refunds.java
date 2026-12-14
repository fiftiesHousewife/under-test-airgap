package io.github.fiftieshousewife.airgap.localstart.explore.lending.transfers;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A loan's overpayment refunded to another account, as an application whose ids the document types as text with no
// example, and whose code parses each with Long.valueOf, so a marker is a 500 and each id ends up sent 1. The loan is
// then looked up by its account's id alone, so a lookup by 1 can't tell which field it followed, and no loan is a 404
public final class Refunds {

    private static final List<String> IDS = Arrays.asList("fromOfficeId", "fromClientId", "fromAccountId",
            "toOfficeId", "toClientId");
    private static final String LOAN = "SELECT * FROM m_loan WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_account_transfer (from_office_id, amount, description)"
            + " VALUES (?, ?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    Refunds(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Refunds(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<String> missing = IDS.stream().filter(id -> body.get(id) == null).findFirst();
        if (missing.isPresent()) {
            return Response.mandatory(missing.get());
        }
        final Map<String, Long> ids = new LinkedHashMap<>();
        IDS.forEach(id -> ids.put(id, Long.valueOf(String.valueOf(body.get(id)))));
        try {
            final List<Map<String, Object>> loan = tables.query(LOAN, "m_loan", ids.get("fromAccountId"));
            record.query(LOAN, List.of(String.valueOf(ids.get("fromAccountId"))), loan);
            return loan.isEmpty() ? Response.missing("Loan", ids.get("fromAccountId")) : refunded(ids);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response refunded(final Map<String, Long> ids) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("from_office_id", ids.get("fromOfficeId"));
        row.put("amount", 1);
        row.put("description", "refund");
        final long id = tables.insert("m_account_transfer", row);
        record.insert(INSERT, Arrays.asList(ids.get("fromOfficeId"), 1, "refund"), id);
        return Response.ok(id);
    }
}
