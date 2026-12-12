package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

// Loan products: a name, which must be sent, and the repayment rules RepaymentDays checks. A product may name a
// delinquency bucket by its id, found only once the product has passed validation, as it is saved: a bucket that
// doesn't exist is an exception no handler turns into an error, so the response is a bare 500
final class Products {

    private final ProductRows rows;

    Products(final LendingTables tables, final LendingRecord record) {
        this.rows = new ProductRows(tables, record);
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Response> wrong = RepaymentDays.wrong(body).map(Optional::of).orElseGet(() -> unnamed(body));
        if (wrong.isPresent()) {
            return wrong.get();
        }
        return rows.saved(body, "m_product_loan",
                "INSERT INTO m_product_loan (name, delinquency_bucket_id) VALUES (?, ?)");
    }

    private static Optional<Response> unnamed(final Map<?, ?> body) {
        final Object name = body.get("name");
        return name == null || String.valueOf(name).isEmpty() ? Optional.of(Response.mandatory("name"))
                : Optional.empty();
    }
}
