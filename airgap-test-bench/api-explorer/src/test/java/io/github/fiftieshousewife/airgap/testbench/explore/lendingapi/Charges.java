package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Charge;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ChargeRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.LoanRepository;

// POST /api/loans/{loanId}/charges: a charge on a loan that must be there, its amount above nothing
public final class Charges {

    private final LoanRepository loans;
    private final ChargeRepository charges;

    public Charges(final LoanRepository loans, final ChargeRepository charges) {
        this.loans = loans;
        this.charges = charges;
    }

    public String create(@PathVariable("loanId") final Long loanId, final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final long loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFound("loan.not.found"))
                .id();
        if (!body.has("amount") || body.get("amount").getAsBigDecimal().signum() <= 0) {
            throw new IllegalArgumentException("charge.amount.positive");
        }
        return Offices.created(charges.save(new Charge(null, loan, body.get("amount").getAsBigDecimal())).id());
    }
}
