package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;

// Loan products: a name and a short name, which must be sent, the short name 4 characters at most and unique, as
// the table keeps it, and the repayment rules RepaymentDays checks. A product may name a
// delinquency bucket by its id, found only once the product has passed validation, as it is saved: a bucket that
// doesn't exist is a 404 (see ProductRows)
public final class Products {

    static final String SHORT_NAME = "shortName";
    private static final int SHORTEST = 4;
    private final ProductRows rows;

    public Products(final LendingTables tables, final LendingRecord record) {
        this.rows = new ProductRows(tables, record);
    }

    public Response create(final Map<?, ?> body) throws IOException {
        final Optional<Response> wrong = RepaymentDays.wrong(body).map(Optional::of).orElseGet(() -> unnamed(body))
                .map(Optional::of).orElseGet(() -> shortNameWrong(body));
        if (wrong.isPresent()) {
            return wrong.get();
        }
        return rows.saved(body, "m_product_loan",
                "INSERT INTO m_product_loan (name, short_name, delinquency_bucket_id) VALUES (?, ?, ?)");
    }

    private static Optional<Response> shortNameWrong(final Map<?, ?> body) {
        final Object shortName = body.get(SHORT_NAME);
        if (shortName == null || String.valueOf(shortName).isEmpty()) {
            return Optional.of(Response.mandatory(SHORT_NAME));
        }
        return String.valueOf(shortName).length() > SHORTEST ? Optional.of(Response.tooLong(SHORT_NAME, SHORTEST))
                : Optional.empty();
    }

    private static Optional<Response> unnamed(final Map<?, ?> body) {
        final Object name = body.get("name");
        return name == null || String.valueOf(name).isEmpty() ? Optional.of(Response.mandatory("name"))
                : Optional.empty();
    }
}
