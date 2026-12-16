package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field a failure says takes no more than so many characters is sent its value cut to that many: a short code a
// marker, made to be unique, is longer than
class LengthLimitTest {

    @Test
    void sendsAFieldItsValueCutToTheMostCharactersAFailureSaysItTakes() {
        final CreateTries tries = tries(fields(field("shortName", "string", null)));
        final String marker = tries.body().get("shortName");

        final Map<String, String> body = RecordedTries.afterRead(tries, failed(400,
                "{\"errors\":[{\"defaultUserMessage\":\"The parameter `shortName` exceeds max length of 4.\","
                        + "\"parameterName\":\"shortName\"}]}"))
                .getBody();

        assertThat(body).containsEntry("shortName", UniqueValueMarkers.cut(marker, 4));
    }
}
