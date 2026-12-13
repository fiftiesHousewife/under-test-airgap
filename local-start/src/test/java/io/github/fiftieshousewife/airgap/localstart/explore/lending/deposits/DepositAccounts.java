package io.github.fiftieshousewife.airgap.localstart.explore.lending.deposits;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Deposit accounts, opened on a deposit product whose terms the code reads as an entity: the account copies the
// product's pre-closure rules, read from the object the terms embed without checking it, so terms whose pre-closure
// columns are all NULL, as a row made with SQL holds them, give a 500. No create in the document makes terms. Its
// product's field is named apart from the loan's productId, which the explorer can't yet tell apart by create
public final class DepositAccounts {

    private static final String TERMS = "SELECT * FROM m_deposit_product_terms WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_deposit_account (product_terms_id, penal_applicable) "
            + "VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    DepositAccounts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new DepositAccounts(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Long> product = BodyValues.wholeNumber(body, "depositProductId");
        if (!product.isPresent()) {
            return Response.mandatory("depositProductId");
        }
        try {
            final List<Map<String, Object>> found = tables.query(TERMS, "m_deposit_product_terms", product.get());
            record.query(TERMS, Collections.singletonList(product.get()), found);
            return found.isEmpty() ? Response.missing("Deposit product", product.get())
                    : opened(DepositTerms.of(found.get(0)));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response opened(final DepositTerms terms) throws SQLException, IOException {
        final PreClosureDetail detail = terms.preClosureDetail();
        final boolean applicable = applicable(detail);
        final long id = tables.insert("m_deposit_account", Map.of("product_terms_id", terms.getId(),
                "penal_applicable", applicable));
        record.insert(INSERT, List.of(terms.getId(), applicable), id);
        return Response.ok(id);
    }

    private static boolean applicable(final PreClosureDetail detail) {
        return detail.isPenalApplicable();
    }
}
