package io.github.fiftieshousewife.airgap.localstart.explore.lending.payments;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

// Payments, each kept only as the record of the request that made it, and settled by a command on its row; a payment
// the command names that the record doesn't hold as one is a 404
public final class Payments {

    private static final String SETTLE_BY_ID = "UPDATE m_request_log SET result = 'SETTLED' "
            + "WHERE id = ? AND action = ?";
    private final RequestLog log;
    private final LendingTables tables;
    private final LendingRecord record;

    Payments(final LendingTables tables, final LendingRecord record) {
        this.log = new RequestLog(tables, record);
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Payments(tables, record)::create;
    }

    public static Create settling(final LendingTables tables, final LendingRecord record) {
        return new Payments(tables, record)::settle;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("paymentReference") == null) {
            return Response.mandatory("paymentReference");
        }
        try {
            final long request = log.logged("PAYMENT", body.get("paymentReference"));
            log.saved(request, "PAID");
            return Response.ok(request);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    // The command on the payment in the path, which the server hands over as the body's id
    Response settle(final Map<?, ?> body) throws IOException {
        final Object id = body.get("id");
        try {
            final int updated = tables.update(SETTLE_BY_ID, List.of(id, "PAYMENT"));
            record.update(SETTLE_BY_ID, List.of(id, "PAYMENT"), updated);
            return updated == 0 ? Response.missing("Payment", id) : Response.ok(Long.parseLong(String.valueOf(id)));
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }
}
