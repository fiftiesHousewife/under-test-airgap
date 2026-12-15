package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Errors;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Working-capital products: their payment allocations checked first (see WorkingCapitalAllocations), then every
// error the validator gathers at once: a name, payment allocations and a multiple, each of which must be sent, and a
// delinquency start type, which needs a delinquency bucket. The bucket is found only as the product is saved: one that
// doesn't exist is an exception no handler turns into an error, so the response is a bare 500
public final class WorkingCapitalProducts {

    private static final Errors PRODUCT = new Errors("WORKINGCAPITALLOANPRODUCT");
    private static final String BUCKET = "delinquencyBucketId";
    private final ProductRows rows;

    public WorkingCapitalProducts(final LendingTables tables, final LendingRecord record) {
        this.rows = new ProductRows(tables, record);
    }

    public Response create(final Map<?, ?> body) throws IOException {
        WorkingCapitalAllocations.check(body);
        final Optional<Response> wrong = invalid(body);
        if (wrong.isPresent()) {
            return wrong.get();
        }
        return rows.saved(body, "m_wc_loan_product",
                "INSERT INTO m_wc_loan_product (name, delinquency_bucket_id) VALUES (?, ?)");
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
}
