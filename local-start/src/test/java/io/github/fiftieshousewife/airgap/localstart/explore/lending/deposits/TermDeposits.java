package io.github.fiftieshousewife.airgap.localstart.explore.lending.deposits;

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

// Term deposits, opened on a product of the table savings products share, told apart by a type: the product is
// checked to exist by its id alone, then read by its id and the term type, so the first product of the table, a
// savings product, passes the first lookup and fails the second, which holds the type in a list of the deposit types,
// recorded as the agent records a list: one placeholder in the statement's shape, a value bound for each item. No term
// product is kept until the term products' create makes one, and the document's example of the product is the savings
// product's id
public final class TermDeposits {

    private static final int TERM = 2;
    private static final int RECURRING = 3;
    private static final String EXISTS = "SELECT id FROM m_shared_product WHERE id = ?";
    private static final String OF_TYPES = "SELECT * FROM m_shared_product WHERE id = ? AND product_type IN (?, ?)";
    private static final String OF_TYPES_SHAPE = "SELECT * FROM m_shared_product WHERE id = ? AND product_type IN (?)";
    private static final String INSERT = "INSERT INTO m_term_deposit (product_id) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    TermDeposits(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new TermDeposits(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Long> product = BodyValues.wholeNumber(body, "termProductId");
        if (!product.isPresent()) {
            return Response.mandatory("termProductId");
        }
        try {
            return onProduct(product.get());
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response onProduct(final long product) throws SQLException, IOException {
        if (read(EXISTS, List.of(product)).isEmpty()) {
            return Response.missing("Product", product);
        }
        final List<Object> values = List.of(product, TERM, RECURRING);
        final List<Map<String, Object>> found = tables.query(OF_TYPES, "m_shared_product", values);
        record.query(OF_TYPES_SHAPE, values, found);
        return found.isEmpty() ? Response.missing("Term deposit product", product)
                : opened(product);
    }

    private List<Map<String, Object>> read(final String sql, final List<Object> values)
            throws SQLException, IOException {
        final List<Map<String, Object>> found = tables.query(sql, "m_shared_product", values);
        record.query(sql, values, found);
        return found;
    }

    private Response opened(final long product) throws SQLException, IOException {
        final long id = tables.insert("m_term_deposit", Map.of("product_id", product));
        record.insert(INSERT, List.of(product), id);
        return Response.ok(id);
    }
}
