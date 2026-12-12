package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A lookup that found no row, by a value several fields hold, as an example two fields share: the create waits on the
// lookup's table, whose row is then made to meet it, as no one field can be sent another value
class SharedValueLookupTest {

    @Test
    void waitsOnTheTableOfALookupByAValueSeveralFieldsHold() {
        final CreateTries tries = tries(fields(field("bucketId", "integer", "1"),
                field("inMultiplesOf", "integer", "1")));
        tries.after(failed(400, "Validation errors exist."));
        tries.after(failed(400, "The parameter `bucketId` is mandatory."));
        tries.after(failed(400, "The parameter `inMultiplesOf` is mandatory."));
        final Next next = tries.after(failed(500, "Internal Server Error", reference("m_bucket", "1")));

        assertThat(next.getWaitingOn()).isNotNull().extracting(Lookup::getTable).isEqualTo("m_bucket");
    }
}
