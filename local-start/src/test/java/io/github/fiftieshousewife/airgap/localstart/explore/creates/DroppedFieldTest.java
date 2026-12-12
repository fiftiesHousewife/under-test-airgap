package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A field left out with every other optional one, when failures changed nothing, is sent the value it last held again
// once a failure says it is mandatory, as leaving it out showed nothing wrong with that value
class DroppedFieldTest {

    @Test
    void sendsAFieldLeftOutWithTheOtherOptionalOnesItsExampleWhenAFailureSaysItIsMandatory() {
        final CreateTries tries = tries(fields());
        tries.after(failed(403, "Repayments rescheduled date should be before from date or after to date."));
        tries.after(failed(403, "Repayments rescheduled date should be before from date or after to date."));
        final Next next = tries.after(failed(400, "The parameter `locale` is mandatory."));

        assertThat(next.getBody()).containsEntry("locale", "en_GB");
    }

    @Test
    void sendsAFieldLeftOutWithTheOtherOptionalOnesTheRowItHeldWhenAFailureSaysItIsMandatory() {
        final CreateTries tries = tries(fields(field("productId", "integer", "7")));
        tries.after(failed(404, "Loan product with identifier 7 does not exist", reference("m_product_loan", "7")));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        final Next next = tries.after(failed(400, "The parameter `productId` is mandatory."));

        assertThat(next.getBody()).containsEntry("productId", "1");
    }
}
