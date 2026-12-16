package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import org.junit.jupiter.api.Test;

// A value a failure offers a field, as a report's type must be one of three
class OfferedValueTest {

    @Test
    void sendsAFieldTheFirstValueAFailureOffersIt() {
        final CreateTries tries = tries(fields(field("reportType", "string", null)));
        final String text = "{\"errors\": [{\"parameterName\": \"reportType\", \"developerMessage\": \"The parameter"
                + " `reportType` must be one of [ Table, Chart, SMS ] .\", \"value\": \""
                + tries.body().get("reportType") + "\"}]}";

        assertThat(RecordedTries.afterRead(tries, TryOutcome.builder().status(400).text(text).build()).getBody())
                .containsEntry("reportType", "Table");
    }

    // Another field gives the same example, so the first try sent a marker; the values offered hold the example
    @Test
    void sendsAFieldItsExampleWhenTheValuesAFailureOffersHoldIt() {
        final CreateTries tries = tries(fields(field("interestPostingPeriodType", "integer", "4"),
                field("interestCalculationType", "integer", "4")));
        final String text = "{\"errors\": [{\"parameterName\": \"interestPostingPeriodType\", \"developerMessage\":"
                + " \"The parameter `interestPostingPeriodType` must be one of [ 1, 4, 5, 6 ] .\", \"value\": \""
                + tries.body().get("interestPostingPeriodType") + "\"}]}";

        assertThat(RecordedTries.afterRead(tries, TryOutcome.builder().status(400).text(text).build()).getBody())
                .containsEntry("interestPostingPeriodType", "4");
    }

    // The example was sent first and failed, so the first value offered is sent instead
    @Test
    void sendsTheFirstValueOfferedWhenTheFieldWasSentItsExampleBefore() {
        final CreateTries tries = tries(fields(field("financialActivityId", "integer", "200")));
        final String text = "{\"errors\": [{\"parameterName\": \"financialActivityId\", \"developerMessage\":"
                + " \"The parameter `financialActivityId` must be one of [ 100, 101, 200 ] .\", \"value\": \"200\"}]}";

        assertThat(RecordedTries.afterRead(tries, TryOutcome.builder().status(400).text(text).build()).getBody())
                .containsEntry("financialActivityId", "100");
    }
}
