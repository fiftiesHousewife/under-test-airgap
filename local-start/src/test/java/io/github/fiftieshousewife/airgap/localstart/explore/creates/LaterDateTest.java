package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A date the first try sent as the run's date, which a failure is about, as one that must be in the future
class LaterDateTest {

    @Test
    void sendsADateASentenceIsAboutAMonthLaterWrittenAsBefore() {
        assertThat(tries(fields()).after(failed(400, "The parameter `submittedOnDate` must be in the future"))
                .getBody()).containsEntry("submittedOnDate", "11 January 2027");
    }
}
