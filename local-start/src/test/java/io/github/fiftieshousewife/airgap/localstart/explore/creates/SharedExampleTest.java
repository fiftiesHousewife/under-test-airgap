package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

// A field said mandatory after it was left out is sent a marker, not an example other fields share, so a lookup of
// its value is traced to it alone, as in the first body
class SharedExampleTest {

    @Test
    void sendsAFieldSaidMandatoryAMarkerWhenItsExampleIsShared() {
        final CreateTries tries = tries(fields(field("bucketId", "integer", "1"),
                field("inMultiplesOf", "integer", "1")));
        tries.after(failed(400, "Validation errors exist."));
        final Map<String, String> body = tries.after(failed(400, "The parameter `bucketId` is mandatory.")).getBody();

        assertThat(body.get("bucketId")).isNotNull().isNotEqualTo("1");
    }
}
