package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Loan;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.LoanRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ProductRepository;
import lombok.Builder;

// POST /api/loans: a loan is lent to a client that must be there, on a loan product that must be there, and its
// principal is above nothing
@Builder
public final class Loans {

    private final ClientRepository clients;
    private final ProductRepository products;
    private final LoanRepository loans;

    public String create(final String text) {
        final JsonObject body = sent(text);
        final long client = clients.findById(body.get("clientId").getAsLong())
                .orElseThrow(() -> new NotFound("client.not.found"))
                .id();
        final long product = products.findById(body.get("productId").getAsLong())
                .orElseThrow(() -> new NotFound("product.not.found"))
                .id();
        if (body.get("principal").getAsBigDecimal().signum() <= 0) {
            throw new IllegalArgumentException("loan.principal.positive");
        }
        return Offices.created(loans.save(new Loan(null, client, product)).id());
    }

    private static JsonObject sent(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("clientId") || !body.has("productId") || !body.has("principal")) {
            throw new IllegalArgumentException("loan.client.product.and.principal.required");
        }
        return body;
    }
}
