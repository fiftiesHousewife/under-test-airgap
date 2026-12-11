package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// The messages of the exceptions a try's request met, which the agent keeps, read with its response
class ThrownTextTest {

    @Test
    void changesAFieldWhoseMarkerOnlyAnExceptionQuotes() {
        final CreateTries tries = tries(fields(field("chargeTimeType", "string", null)));
        final String marker = tries.body().get("chargeTimeType");

        assertThat(tries.after(TryOutcome.builder().status(500).text("{\"status\": 500}")
                .thrown("java.lang.NumberFormatException: For input string: \"" + marker + "\"").build()).getBody())
                .doesNotContainEntry("chargeTimeType", marker);
    }

    @Test
    void readsTheValuesAResponseOffersAlongsideTheExceptions() {
        final CreateTries tries = tries(fields(field("frequencyType", "string", null)));
        final String text = "{\"errors\": [{\"parameterName\": \"frequencyType\", \"developerMessage\": \"The parameter"
                + " `frequencyType` must be one of [ DAYS, WEEKS ] .\"}]}";

        assertThat(tries.after(TryOutcome.builder().status(400).text(text).thrown("Validation errors exist.").build())
                .getBody()).containsEntry("frequencyType", "DAYS");
    }
}
