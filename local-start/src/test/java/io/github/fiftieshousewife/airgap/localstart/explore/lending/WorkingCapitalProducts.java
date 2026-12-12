package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Working-capital products: their payment allocations checked first (see WorkingCapitalAllocations), then every
// error the validator gathers at once: a name, payment allocations and a multiple, each of which must be sent, and a
// delinquency start type, which needs a delinquency bucket. The bucket is found only as the product is saved: one that
// doesn't exist is an exception no handler turns into an error, so the response is a bare 500
final class WorkingCapitalProducts {

    private static final Errors PRODUCT = new Errors("WORKINGCAPITALLOANPRODUCT");
    private static final String BUCKET = "delinquencyBucketId";
    private final LendingTables tables;
    private final LendingRecord record;

    WorkingCapitalProducts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        WorkingCapitalAllocations.check(body);
        final Optional<Response> wrong = invalid(body);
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

    private static Optional<Response> invalid(final Map<?, ?> body) {
        final List<Map<String, Object>> errors = new ArrayList<>();
        Arrays.asList("name", "paymentAllocation", "inMultiplesOf").stream()
                .filter(field -> body.get(field) == null || String.valueOf(body.get(field)).isEmpty())
                .forEach(field -> errors.add(PRODUCT.mandatory(field)));
        if (body.get("delinquencyStartType") != null && body.get(BUCKET) == null) {
            errors.add(PRODUCT.failed("delinquencyStartType",
                    "cannot.enable.delinquency.start.type.without.delinquency.bucket"));
        }
        return errors.isEmpty() ? Optional.empty() : Optional.of(Response.invalid(errors));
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
            final long id = tables.insert("m_wc_loan_product", row);
            record.insert("INSERT INTO m_wc_loan_product (name, delinquency_bucket_id) VALUES (?, ?)",
                    new ArrayList<>(row.values()), id);
            return id;
        } catch (SQLException rejected) {
            throw new IOException(rejected);
        }
    }
}
