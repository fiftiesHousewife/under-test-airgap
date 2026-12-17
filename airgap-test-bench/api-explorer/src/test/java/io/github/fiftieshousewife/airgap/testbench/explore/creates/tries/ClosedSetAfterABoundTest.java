package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClosedSetAfterABoundTest {

    private static final String FROM = "charts.chartSlabs.fromPeriod";
    private static final String START_INCORRECT = "{\"errors\":[{\"developerMessage\":\"Failed data validation due"
            + " to: chart.slabs.range.start.incorrect.\",\"args\":[{},{\"value\":[90,0]}]}]}";

    @Test
    @DisplayName("A field sent the bound another field set, then compared with a closed set, is sent the set's first")
    void sendsTheClosedSetsFirstValueAfterTheBound() {
        final CreateTries tries = tries(fields(field(FROM, "integer", null),
                field("charts.chartSlabs.toPeriod", "integer", "90")));
        tries.after(TryOutcome.builder().status(400).text("{\"errors\":[{\"developerMessage\":\"fromperiod.greater"
                + ".than.to.period\"}]}").codeValues(Collections.singletonMap(FROM, Arrays.asList("90"))).build());
        assertThat(tries.after(TryOutcome.builder().status(400).text(START_INCORRECT).codeValues(
                Collections.singletonMap(FROM, Arrays.asList("1", "0"))).build()).getBody()).containsEntry(FROM, "1");
    }
}
