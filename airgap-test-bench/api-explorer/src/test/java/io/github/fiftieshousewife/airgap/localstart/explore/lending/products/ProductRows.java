package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A product saved once it has passed validation: the delinquency bucket it names, by its id, found first; a bucket
// that doesn't exist is a 404 naming the bucket's id
final class ProductRows {

    private static final String BUCKET = "delinquencyBucketId";
    private static final int UNIQUE_BROKEN = 23_505;
    private final LendingTables tables;
    private final LendingRecord record;

    ProductRows(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    // The product saved in the table, by the INSERT the record shows
    Response saved(final Map<?, ?> body, final String table, final String insert) throws IOException {
        final Optional<Long> bucket = BodyValues.wholeNumber(body, BUCKET);
        if (bucket.isPresent() && !bucketFound(bucket.get())) {
            return Response.bucketNotFound(bucket.get());
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        if (body.containsKey(Products.SHORT_NAME)) {
            row.put("short_name", String.valueOf(body.get(Products.SHORT_NAME)));
        }
        row.put("delinquency_bucket_id", bucket.orElse(null));
        return inserted(table, insert, row);
    }

    // A row that breaks a unique key fails as the database's error, recorded as the agent records a failed INSERT
    private Response inserted(final String table, final String insert, final Map<String, Object> row)
            throws IOException {
        try {
            final long id = tables.insert(table, row);
            record.insert(insert, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException rejected) {
            if (rejected.getErrorCode() != UNIQUE_BROKEN) {
                throw new IOException(rejected);
            }
            record.failed(insert, new ArrayList<>(row.values()), UNIQUE_BROKEN);
            return Response.dataIntegrity(null);
        }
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
}
