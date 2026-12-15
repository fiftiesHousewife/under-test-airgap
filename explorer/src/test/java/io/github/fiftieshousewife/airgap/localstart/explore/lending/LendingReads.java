package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The small lending API's reads: a loan's charge, a loan by its external id or its id, and a loan's approved amount
final class LendingReads {

    private static final Pattern LOAN = Pattern.compile("/api/loans/([^/]+)");
    private static final Pattern APPROVED = Pattern.compile("/api/loans/([^/]+)/approved-amount");
    private static final Pattern EXTERNAL = Pattern.compile("/api/loans/external-id/([^/]+)");
    private static final Pattern CHARGE = Pattern.compile("/api/loans/([^/]+)/charges/([^/]+)");

    private LendingReads() {
    }

    static Response read(final String path, final Lending lending, final LoanCharges charges) throws IOException {
        final Matcher charge = CHARGE.matcher(path);
        if (charge.matches()) {
            return charges.read(charge);
        }
        final Matcher external = EXTERNAL.matcher(path);
        if (external.matches()) {
            return lending.loanByExternalId(external);
        }
        final Matcher approved = APPROVED.matcher(path);
        if (approved.matches()) {
            return lending.loan(approved);
        }
        final Matcher loan = LOAN.matcher(path);
        return loan.matches() ? lending.loan(loan) : Response.notFound();
    }

}
