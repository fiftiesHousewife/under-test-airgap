package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Loan products: a name, which must be sent, and the repayment rules RepaymentDays checks. A product may name a
// delinquency bucket by its id, found only once the product has passed validation, as it is saved: a bucket that
// doesn't exist is an exception no handler turns into an error, so the response is a bare 500
final class Products {

    private static final String BUCKET = "delinquencyBucketId";
    private final LendingTables tables;
    private final LendingRecord record;

    Products(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Response> wrong = RepaymentDays.wrong(body).map(Optional::of).orElseGet(() -> unnamed(body));
        if (wrong.isPresent()) {
            return wrong.get();
        }
        final Optional<Long> bucket = Lending.wholeNumber(body, BUCKET);
        if (bucket.isPresent() && !bucketFound(bucket.get())) {
            return Response.serverError();
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        row.put("delinquency_bucket_id", bucket.orElse(null));
        return Response.ok(insert(row));
    }

    private static Optional<Response> unnamed(final Map<?, ?> body) {
        final Object name = body.get("name");
        return name == null || String.valueOf(name).isEmpty() ? Optional.of(Response.mandatory("name"))
                : Optional.empty();
    }

    private boolean bucketFound(final long id) throws IOException {
        try {
            final List<Map<String, Object>> rows = tables.found("m_delinquency_bucket", "id", id);
            record.query("SELECT id FROM m_delinquency_bucket WHERE id = ?", Collections.singletonList(id), rows);
            return !rows.isEmpty();
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private long insert(final Map<String, Object> row) throws IOException {
        try {
            final long id = tables.insert("m_product_loan", row);
            record.insert("INSERT INTO m_product_loan (name, delinquency_bucket_id) VALUES (?, ?)",
                    new ArrayList<>(row.values()), id);
            return id;
        } catch (SQLException rejected) {
            throw new IOException(rejected);
        }
    }
}
