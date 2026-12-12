package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A field a failure says the application doesn't take is left out at once, and isn't added if it wasn't sent
class NotTakenTest {

    private static final String NOT_SUPPORTED = "The parameter capitalizedIncomeType is not supported.";

    @Test
    void leavesOutAtOnceAFieldAFailureSaysIsNotSupported() {
        final CreateTries tries = tries(fields(field("capitalizedIncomeType.code", "string", null)));

        assertThat(tries.after(failed(400, NOT_SUPPORTED)).getBody()).doesNotContainKey("capitalizedIncomeType.code");
    }

    @Test
    void addsNoFieldAFailureSaysIsNotSupported() {
        final CreateTries tries = tries(fields(field("capitalizedIncomeType.code", "string", "FEE")));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));

        assertThat(tries.after(failed(400, NOT_SUPPORTED)).getBody()).doesNotContainKey("capitalizedIncomeType.code");
    }
}
