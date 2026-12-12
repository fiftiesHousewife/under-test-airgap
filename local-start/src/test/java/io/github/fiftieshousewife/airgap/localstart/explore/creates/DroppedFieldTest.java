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

    // An example two fields give can't be traced to one of them in the SQL, so the field comes back as first sent
    @Test
    void sendsANumberFieldLeftOutAMarkerWhenAFailureSaysItIsMandatoryAndAnotherFieldGivesItsExample() {
        final CreateTries tries = tries(fields(field("bucketId", "integer", "1"),
                field("inMultiplesOf", "integer", "1")));
        tries.after(failed(403, "Repayments rescheduled date should be before from date or after to date."));
        tries.after(failed(403, "Repayments rescheduled date should be before from date or after to date."));
        final Next next = tries.after(failed(400, "The parameter `bucketId` is mandatory."));

        assertThat(next.getBody().get("bucketId")).isNotEqualTo("1").containsOnlyDigits();
    }

    // A true-or-false field has no marker: its example comes back, however many fields give it
    @Test
    void sendsATrueOrFalseFieldItsExampleWhenAFailureSaysItIsMandatoryAndAnotherFieldGivesIt() {
        final CreateTries tries = tries(fields(field("recalculated", "boolean", "false"),
                field("linked", "boolean", "false")));
        final Next next = tries.after(failed(400, "The parameter `recalculated` is mandatory."));

        assertThat(next.getBody()).containsEntry("recalculated", "false");
    }

    // The failure went away while the order's marker was left out and came back with it: the marker caused it
    @Test
    void sendsAFieldItsExampleWhenItsMarkerSentAgainBringsBackTheFailureLeavingItOutTookAway() {
        final CreateTries tries = tries(fields(field("order", "integer", "1"),
                field("inMultiplesOf", "integer", "1")));
        tries.after(failed(400, "The provided orders must be between 1 and 6."));
        tries.after(failed(400, "The parameter `order` is mandatory."));
        final Next next = tries.after(failed(400, "The provided orders must be between 1 and 6."));

        assertThat(next.getBody()).containsEntry("order", "1");
    }
}
