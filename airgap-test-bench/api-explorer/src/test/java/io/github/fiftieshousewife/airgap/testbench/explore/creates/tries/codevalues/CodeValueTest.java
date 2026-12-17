package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.codevalues;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.takes;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field whose value isn't among those the application's code takes for it, by its whole path (see CreateRules), is
// sent the first of them, or the first the document's list for it holds too
class CodeValueTest {

    private static final String RULE = "paymentAllocation.paymentAllocationOrder.paymentAllocationRule";

    private static Map<String, String> afterRuleValues(final CreateTries tries) {
        takes(tries, Map.of(RULE, List.of("DUE_FEE", "DUE_PENALTY")));
        return tries.after(TryOutcome.builder().status(400).text("{}").build()).getBody();
    }

    @Test
    void sendsTheFirstValueTheCodeTakesToAFieldWhoseValueItDoesNotTake() {
        final CreateTries tries = tries(fields(field(RULE, "string", "PENALTY")));

        assertThat(afterRuleValues(tries))
                .containsEntry(RULE, "DUE_FEE");
    }

    @Test
    void offersNoNameOfAConstantToAFieldOfAnotherType() {
        final CreateTries tries = tries(fields(field("accountingRule", "integer", "1")));

        takes(tries, Map.of("accountingRule", List.of("NONE", "CASH_BASED")));
        assertThat(tries.after(TryOutcome.builder().status(400).text("{}").build()).getBody())
                .doesNotContainEntry("accountingRule", "NONE");
    }

    // The document lists the field's values too: the code's values meet that list, so the one both hold is sent
    @Test
    void sendsTheValueTheCodeTakesThatTheDocumentAlsoLists() {
        final CreateTries tries = tries(fields(Field.builder().name(RULE).type("string").example("OTHER")
                .allowed(Arrays.asList("OTHER", "DUE_PENALTY")).build()));

        assertThat(afterRuleValues(tries))
                .containsEntry(RULE, "DUE_PENALTY");
    }
}
