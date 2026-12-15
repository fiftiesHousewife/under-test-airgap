package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import org.junit.jupiter.api.Test;

// A lookup of a field's example, as a loan product's account ids are looked up once their examples are sent, and as an
// application checks an external id is free
class ExampleLookupTest {

    @Test
    void sendsAFieldWhoseExampleALookupFoundNoRowForTheIdOfARowThatMeetsIt() {
        final CreateTries tries = tries(fields(field("fundSourceAccountId", "integer", "4")));

        assertThat(tries.after(failed(404, "General Ledger account with identifier 4 does not exist",
                reference("acc_gl_account", "4"))).getBody()).containsEntry("fundSourceAccountId", "1");
    }

    // The application checks the example's external id is free in its own table, by a unique column, before a code
    // value it reads fails: the example is kept, not swapped for a row's external id, which would clash with that row
    @Test
    void keepsAnExampleALookupByAUniqueColumnFoundNoRowFor() {
        final CreateTries tries = tries(fields(field("externalId", "string", "EXT-001")));

        assertThat(tries.after(failed(404, "Code value with identifier 9 does not exist",
                Lookup.builder().table("m_loan_originator").column("external_id").value("EXT-001").unique(true)
                        .build())).getBody()).containsEntry("externalId", "EXT-001");
    }

    // A lookup by a column no unique key holds, as a name a create is matched to a row by, still sends a row's value
    @Test
    void sendsARowsValueForAnExampleALookupByAnotherColumnFoundNoRowFor() {
        final CreateTries tries = tries(fields(field("originatorName", "string", "Main")));

        assertThat(tries.after(failed(404, "Code value with identifier 9 does not exist",
                Lookup.builder().table("m_loan_originator").column("name").value("Main").build())).getBody())
                .containsEntry("originatorName", "a1");
    }
}
