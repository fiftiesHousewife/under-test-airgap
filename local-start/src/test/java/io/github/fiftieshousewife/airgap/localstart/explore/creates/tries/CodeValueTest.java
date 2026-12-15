package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field whose value isn't among those the application's code turns its name into (see CodeValues) is sent the
// first of them, or the first the document's list for it holds too; a list item's field is matched by the last part of
// its path
class CodeValueTest {

    private static final String RULE = "paymentAllocation.paymentAllocationOrder.paymentAllocationRule";

    private static Map<String, String> afterRuleValues(final CreateTries tries) {
        return tries.after(TryOutcome.builder().status(400).text("{}").codeValues(Collections.singletonMap(
                "paymentAllocationRule", Arrays.asList("DUE_FEE", "DUE_PENALTY"))).build()).getBody();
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

        assertThat(tries.after(TryOutcome.builder().status(400).text("{}").codeValues(Collections.singletonMap(
                "accountingRule", Arrays.asList("NONE", "CASH_BASED"))).build()).getBody())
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
