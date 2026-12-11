package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A lookup of a field's example, as a loan product's account ids are looked up once their examples are sent
class ExampleLookupTest {

    @Test
    void sendsAFieldWhoseExampleALookupFoundNoRowForTheIdOfARowThatMeetsIt() {
        final CreateTries tries = tries(fields(field("fundSourceAccountId", "integer", "4")));
        tries.after(failed(400, "The parameter `fundSourceAccountId` is invalid " + tries.body()
                .get("fundSourceAccountId") + "."));

        assertThat(tries.after(failed(404, "General Ledger account with identifier 4 does not exist",
                reference("acc_gl_account", "4"))).getBody()).containsEntry("fundSourceAccountId", "1");
    }
}
