package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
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

        assertThat(RecordedTries.afterRead(tries, TryOutcome.builder().status(400).text(text)
                .thrown("Validation errors exist.").build())
                .getBody()).containsEntry("frequencyType", "DAYS");
    }

    @Test
    void sendsAgainADroppedFieldAnExceptionSaysIsNull() {
        final CreateTries tries = tries(fields(field("reschedulingType", "integer", "2")));
        tries.after(LoanCreate.failed(403, "Repayments rescheduled date should be before from date or after to date."));
        tries.after(LoanCreate.failed(403, "Repayments rescheduled date should be before from date or after to date."));
        final Next next = tries.after(TryOutcome.builder().status(500).text("{\"status\": 500}")
                .thrown("java.lang.NullPointerException: Cannot invoke \"java.lang.Integer.intValue()\" because"
                        + " \"reschedulingType\" is null").build());

        assertThat(next.getBody()).containsEntry("reschedulingType", "2");
    }
}
