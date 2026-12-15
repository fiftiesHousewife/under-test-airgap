package io.github.fiftieshousewife.airgap.localstart.explore.lending.payments;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Receipts, each taken at a till: the request is recorded first, as the payments' are, and read back by its id once
// the receipt is taken or not, so each try reads its own row of the record the payments alone made rows in
public final class Receipts {

    private static final String TILL = "SELECT * FROM m_till WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_receipt (till_id) VALUES (?)";
    private final RequestLog log;
    private final LendingTables tables;
    private final LendingRecord record;

    Receipts(final LendingTables tables, final LendingRecord record) {
        this.log = new RequestLog(tables, record);
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Receipts(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Long> till = BodyValues.wholeNumber(body, "tillId");
        if (!till.isPresent()) {
            return Response.mandatory("tillId");
        }
        try {
            final long request = log.logged("RECEIPT", till.get());
            final Response received = received(till.get());
            log.saved(request, String.valueOf(received.getStatus()));
            return received;
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    private Response received(final long till) throws SQLException, IOException {
        final List<Map<String, Object>> found = tables.query(TILL, "m_till", till);
        record.query(TILL, List.of(till), found);
        if (found.isEmpty()) {
            return Response.missing("Till", till);
        }
        final long id = tables.insert("m_receipt", Map.of("till_id", till));
        record.insert(INSERT, List.of(till), id);
        return Response.ok(id);
    }
}
