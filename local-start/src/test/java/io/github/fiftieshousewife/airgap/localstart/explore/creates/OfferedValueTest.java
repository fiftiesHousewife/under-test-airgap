package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A value a failure offers a field, as a report's type must be one of three
class OfferedValueTest {

    @Test
    void sendsAFieldTheFirstValueAFailureOffersIt() {
        final CreateTries tries = tries(fields(field("reportType", "string", null)));
        final String text = "{\"errors\": [{\"parameterName\": \"reportType\", \"developerMessage\": \"The parameter"
                + " `reportType` must be one of [ Table, Chart, SMS ] .\", \"value\": \""
                + tries.body().get("reportType") + "\"}]}";

        assertThat(tries.after(TryOutcome.builder().status(400).text(text).build()).getBody())
                .containsEntry("reportType", "Table");
    }
}
