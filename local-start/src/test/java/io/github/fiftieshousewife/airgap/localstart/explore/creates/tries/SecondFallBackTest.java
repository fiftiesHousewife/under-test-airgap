package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A failure about the state of a row the body names, which changes nothing: the fallback that sends only the required
// fields keeps a field holding the id of a row found for it, and a stop after it reports the failure the whole body
// met, not the one the cut-down body met
class SecondFallBackTest {

    private static final String NOT_ACTIVE = "Loan product is not active";

    @Test
    void keepsAFieldHoldingARowsIdWhenSendingOnlyTheRequiredFields() {
        final CreateTries tries = rowFound();
        tries.after(failed(400, NOT_ACTIVE));

        assertThat(tries.after(failed(400, NOT_ACTIVE)).getBody()).containsEntry("productId", "1");
    }

    @Test
    void reportsTheFailureTheWholeBodyMetWhenItStops() {
        final CreateTries tries = rowFound();
        tries.after(failed(400, NOT_ACTIVE));
        tries.after(failed(400, NOT_ACTIVE));

        assertThat(tries.after(failed(400, "The given id must not be null")).getText()).isEqualTo(NOT_ACTIVE);
    }

    private static CreateTries rowFound() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("productId");
        tries.after(failed(404, "Loan product with identifier " + marker + " does not exist",
                reference("m_product_loan", marker)));
        return tries;
    }
}
