package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.takes;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.Map;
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
        tries.model().add(List.of(Rule.builder()
                .fieldPath(FROM)
                .keyword("maximum")
                .values(List.of("90"))
                .source(RuleSource.COMPARISON)
                .readAt("r-1")
                .build()));
        tries.after(TryOutcome.builder().status(400).text("{\"errors\":[{\"developerMessage\":\"fromperiod.greater"
                + ".than.to.period\"}]}").build());
        takes(tries, Map.of(FROM, List.of("1", "0")));
        assertThat(tries.after(TryOutcome.builder().status(400).text(START_INCORRECT).build()).getBody())
                .containsEntry(FROM, "1");
    }
}
