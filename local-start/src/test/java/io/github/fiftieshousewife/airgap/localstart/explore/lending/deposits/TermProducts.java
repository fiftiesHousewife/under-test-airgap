package io.github.fiftieshousewife.airgap.localstart.explore.lending.deposits;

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

// Term deposit products, kept in the table savings products share, with the term type
public final class TermProducts {

    private static final int TERM = 2;
    private static final String INSERT = "INSERT INTO m_shared_product (name, product_type) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    TermProducts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new TermProducts(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("name") == null) {
            return Response.mandatory("name");
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        row.put("product_type", TERM);
        final List<Object> values = Arrays.asList(row.get("name"), TERM);
        try {
            final long id = tables.insert("m_shared_product", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            record.failed(INSERT, values, unmade.getErrorCode());
            return Response.dataIntegrity(null);
        }
    }
}
