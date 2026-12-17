package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.codevalues;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A failure that names fields the try sent is about them: an optional one it names is left out first, as the rule may
// hold only while it is sent, and the code's values go only to the fields it names; the others keep their values
class OptionalFieldFirstTest {

    @Test
    void leavesOutTheOptionalFieldARuleNamesBeforeMovingAnotherFieldToTheValueItQuotes() {
        final Map<String, String> next = afterTheRule(false);

        assertAll(
                () -> assertThat(next).doesNotContainKey("fixedLength"),
                () -> assertThat(next).containsEntry("transactionProcessingStrategyCode", "standard-strategy"));
    }

    @Test
    void offersTheCodesValuesOnlyToTheFieldsAFailureNamesWhenItNamesSome() {
        assertAll(
                () -> assertThat(afterFailing("{\"errors\": [{\"parameterName\": \"daysInYearType\", "
                        + "\"defaultUserMessage\": \"The parameter `daysInYearType` must be one of [ 1, 360 ] .\"}]}"))
                        .containsEntry("loanScheduleType", "CUMULATIVE"),
                () -> assertThat(afterFailing("Validation errors exist."))
                        .containsEntry("loanScheduleType", "PROGRESSIVE"));
    }

    private static Map<String, String> afterFailing(final String text) {
        final CreateTries tries = tries(fields(Field.builder().name("daysInYearType").type("integer").example("7")
                .required(true).build(), Field.builder().name("loanScheduleType").type("string")
                .example("CUMULATIVE").build()));
        LoanCreate.takes(tries, Map.of("loanScheduleType", List.of("PROGRESSIVE")));
        return tries.after(TryOutcome.builder().status(400).text(text).build()).getBody();
    }

    // A required field the failure names, which the code offers no values for, can't change: the others still get
    // the code's values, or the create would stall
    @Test
    void offersTheOthersTheCodesValuesWhenTheFieldNamedCantChange() {
        assertThat(afterTheRule(true))
                .containsEntry("transactionProcessingStrategyCode", "advanced-allocation-strategy");
    }

    private static Map<String, String> afterTheRule(final boolean fixedLengthRequired) {
        final CreateTries tries = tries(fields(Field.builder().name("fixedLength").type("integer").example("12")
                .required(fixedLengthRequired).build(), Field.builder().name("transactionProcessingStrategyCode")
                .type("string").example("standard-strategy").build()));
        LoanCreate.takes(tries, Map.of("transactionProcessingStrategyCode", List.of("advanced-allocation-strategy")));
        return tries.after(TryOutcome.builder().status(403)
                .text("Fixed Length configuration is only allowed with advanced-allocation-strategy strategy")
                .build()).getBody();
    }

    // A rule naming a list's item by a word of its name, as the charge an optional list names holds another currency:
    // the item is left out, rather than the rule met again on each try
    @Test
    void leavesOutAnOptionalListsItemARuleNamesByAWordOfItsName() {
        final CreateTries tries = tries(fields(Field.builder().name("charges.id").type("integer").example("1").build(),
                Field.builder().name("currencyCode").type("string").example("USD").required(true).build()));

        assertThat(tries.after(TryOutcome.builder().status(403).text("{\"errors\": [{\"parameterName\": \"id\", "
                + "\"defaultUserMessage\": \"Charge and Loan Product must have the same currency.\"}]}").build())
                .getBody()).doesNotContainKey("charges.id").containsEntry("currencyCode", "USD");
    }
}
