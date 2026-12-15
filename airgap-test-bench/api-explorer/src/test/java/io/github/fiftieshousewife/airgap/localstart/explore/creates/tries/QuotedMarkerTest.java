package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A sentence about one field that quotes another field's marker: the marker is the fault, so the field the sentence is
// about keeps its value
class QuotedMarkerTest {

    @Test
    void keepsTheFieldASentenceIsAboutWhenItQuotesAnotherFieldsMarker() {
        final CreateTries tries = tries(fields(field("dateFormat", "string", null)));
        final Next next = tries.after(failed(400, "The parameter `submittedOnDate` is invalid based on the dateFormat:"
                + " `" + tries.body().get("dateFormat") + "` and locale: `en_GB` provided"));

        assertThat(next.getBody()).containsEntry("submittedOnDate", tries.body().get("submittedOnDate"));
    }
}
