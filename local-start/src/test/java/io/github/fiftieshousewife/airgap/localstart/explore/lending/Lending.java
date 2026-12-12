package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A lending application's rules over three tables: a loan needs a client and a product that exist, is found by its id
// or by the external id it was given, and is deleted by its id. Each request runs the statements a real one would
final class Lending {

    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final String LOAN_COLUMNS = "SELECT id, client_id, external_id FROM m_loan WHERE ";
    private final LendingTables tables;
    private final LendingRecord record;

    Lending(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response createClient(final Map<?, ?> body) throws IOException {
        return created("m_client", "INSERT INTO m_client (firstname) VALUES (?)", body);
    }

    Response createProduct(final Map<?, ?> body) throws IOException {
        final Optional<Response> wrong = RepaymentDays.wrong(body);
        return wrong.isPresent() ? wrong.get()
                : created("m_product_loan", "INSERT INTO m_product_loan (name) VALUES (?)", body);
    }

    Response createLoan(final Map<?, ?> body) throws IOException {
        final Optional<Response> wrong = LoanRules.broken(body).map(Optional::of)
                .orElseGet(() -> mandatoryNumber(body, "clientId"))
                .map(Optional::of).orElseGet(() -> mandatoryNumber(body, "productId"));
        if (wrong.isPresent()) {
            return wrong.get();
        }
        final long client = wholeNumber(body, "clientId").orElse(0L);
        final long product = wholeNumber(body, "productId").orElse(0L);
        if (found("SELECT id FROM m_client WHERE id = ?", "m_client", client).isEmpty()) {
            return Response.missing("Client", client);
        }
        if (found("SELECT id FROM m_product_loan WHERE id = ?", "m_product_loan", product).isEmpty()) {
            return Response.missing("Loan product", product);
        }
        return Response.ok(insert("m_loan", "INSERT INTO m_loan (client_id, product_id, external_id) VALUES (?, ?, ?)",
                loanRow(client, product, body.get("externalId"))));
    }

    private static Map<String, Object> loanRow(final long client, final long product, final Object external) {
        final Map<String, Object> loan = new LinkedHashMap<>();
        loan.put("client_id", client);
        loan.put("product_id", product);
        loan.put("external_id", external == null ? null : String.valueOf(external));
        return loan;
    }

    Response loan(final Matcher path) throws IOException {
        final List<Map<String, Object>> rows = loanById(path.group(1));
        return rows.isEmpty() ? Response.missing("Loan", path.group(1))
                : Response.ok((Long) rows.get(0).get("m_loan.id"));
    }

    Response loanByExternalId(final Matcher path) throws IOException {
        final List<Map<String, Object>> rows = found(LOAN_COLUMNS + "external_id = ?", "m_loan", path.group(1));
        return rows.isEmpty() ? Response.missing("Loan with external id", path.group(1))
                : Response.ok((Long) rows.get(0).get("m_loan.id"));
    }

    Response deleteLoan(final Matcher path) throws IOException {
        final List<Map<String, Object>> rows = loanById(path.group(1));
        if (rows.isEmpty()) {
            return Response.missing("Loan", path.group(1));
        }
        final Long id = (Long) rows.get(0).get("m_loan.id");
        delete(id);
        record.update("DELETE FROM m_loan WHERE id = ?", Collections.singletonList(id), 1);
        return Response.ok(id);
    }

    boolean loanExists(final String id) throws IOException {
        return !loanById(id).isEmpty();
    }

    private List<Map<String, Object>> loanById(final String id) throws IOException {
        return NUMBER.matcher(id).matches() ? found(LOAN_COLUMNS + "id = ?", "m_loan", Long.parseLong(id))
                : Collections.emptyList();
    }

    // A row of one column, the field of the same name, which must hold something
    private Response created(final String table, final String sql, final Map<?, ?> body) throws IOException {
        final String field = LendingRecord.insertedColumn(sql);
        final Object value = body.get(field);
        if (value == null || String.valueOf(value).isEmpty()) {
            return Response.mandatory(field);
        }
        return Response.ok(insert(table, sql, Collections.singletonMap(field, value)));
    }

    private static Optional<Response> mandatoryNumber(final Map<?, ?> body, final String field) {
        return wholeNumber(body, field).isPresent() ? Optional.empty() : Optional.of(Response.mandatory(field));
    }

    // A whole number, sent as a JSON number or as text, as the application's JSON reader takes it
    static Optional<Long> wholeNumber(final Map<?, ?> body, final String field) {
        final Object value = body.get(field);
        if (value instanceof Number && new BigDecimal(value.toString()).stripTrailingZeros().scale() <= 0) {
            return Optional.of(((Number) value).longValue());
        }
        return NUMBER.matcher(String.valueOf(value)).matches() ? Optional.of(Long.parseLong(String.valueOf(value)))
                : Optional.empty();
    }

    private long insert(final String table, final String sql, final Map<String, Object> columns) throws IOException {
        try {
            final long id = tables.insert(table, columns);
            record.insert(sql, new ArrayList<>(columns.values()), id);
            return id;
        } catch (SQLException refused) {
            throw new IOException(refused);
        }
    }

    private List<Map<String, Object>> found(final String sql, final String table, final Object value)
            throws IOException {
        try {
            final List<Map<String, Object>> rows = tables.found(table, LendingRecord.lookedUpBy(sql), value);
            record.query(sql, Collections.singletonList(value), rows);
            return rows;
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private void delete(final long id) throws IOException {
        try {
            tables.delete("m_loan", id);
        } catch (SQLException refused) {
            throw new IOException(refused);
        }
    }
}
