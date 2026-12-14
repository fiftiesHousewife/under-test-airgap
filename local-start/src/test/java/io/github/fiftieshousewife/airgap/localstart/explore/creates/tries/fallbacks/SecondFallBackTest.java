package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.fallbacks;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import org.junit.jupiter.api.Test;

// A failure about the state of a row the body names, which changes nothing: a stop on the body cut down to its
// required fields reports the failure the whole body met, not the one the cut-down body met
class SecondFallBackTest {

    private static final String NOT_ACTIVE = "Loan product is not active";

    @Test
    void reportsTheFailureTheWholeBodyMetWhenItStops() {
        final CreateTries tries = tries(fields());
        tries.after(failed(400, NOT_ACTIVE));
        tries.after(failed(400, NOT_ACTIVE));

        assertThat(tries.after(failed(400, "The given id must not be null")).getText()).isEqualTo(NOT_ACTIVE);
    }
}
