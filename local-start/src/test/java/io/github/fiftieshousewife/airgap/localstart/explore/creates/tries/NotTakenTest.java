package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

// A field a failure says the application doesn't take is left out at once, and isn't added if it wasn't sent
class NotTakenTest {

    private static final String MANDATORY = "The parameter `firstDay` is mandatory.";
    private static final String NOT_SUPPORTED = "The parameter capitalizedIncomeType is not supported.";

    @Test
    void leavesOutAtOnceAFieldAFailureSaysIsNotSupported() {
        final CreateTries tries = tries(fields(field("capitalizedIncomeType.code", "string", null)));

        assertThat(tries.after(failed(400, NOT_SUPPORTED)).getBody()).doesNotContainKey("capitalizedIncomeType.code");
    }

    @Test
    void addsNoFieldAFailureSaysIsNotSupported() {
        final CreateTries tries = tries(fields(field("capitalizedIncomeType.code", "string", "FEE")));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));

        assertThat(tries.after(failed(400, NOT_SUPPORTED)).getBody()).doesNotContainKey("capitalizedIncomeType.code");
    }

    @Test
    void leavesOutOnlyTheFieldsEachErrorNamesWhenItsCodeSaysTheyAreNotAllowed() {
        final CreateTries tries = tries(fields(field("annualEir", "number", "43.7"),
                field("paymentAmount", "number", "47.2"), field("calculationStrategy", "string", "TOTAL"),
                field("allocations.order.allocationRule", "string", "DUE_PENALTY"),
                field("allocations.transactionType", "string", "DEFAULT")));
        final String response = "{\"errors\": [" + notAllowed("annualEir") + ", " + notAllowed("paymentAmount") + "]}";

        assertThat(tries.after(failed(400, response)).getBody()).doesNotContainKeys("annualEir", "paymentAmount")
                .containsKeys("calculationStrategy", "allocations.order.allocationRule", "allocations.transactionType");
    }

    private static String notAllowed(final String field) {
        return "{\"defaultUserMessage\": \"Failed data validation due to: not.allowed.for.total.strategy.\","
                + " \"userMessageGlobalisationCode\": \"validation.msg.PRODUCT." + field
                + ".not.allowed.for.total.strategy\", \"parameterName\": \"" + field + "\"}";
    }

    @Test
    void keepsTheFieldAPhraseEndingInAConditionNamesAfterIt() {
        final CreateTries tries = tries(fields(field("firstDayOfMonth", "integer", "10"),
                field("repaymentFrequencyType", "integer", "2")));
        final String response = "{\"errors\": [{\"defaultUserMessage\": \"Failed data validation due to:"
                + " supported.only.for.semi.monthly.repayment.frequency.\", \"userMessageGlobalisationCode\":"
                + " \"validation.msg.product.firstDayOfMonth.supported.only.for.semi.monthly.repayment.frequency\"}]}";

        assertThat(tries.after(failed(400, response)).getBody()).doesNotContainKey("firstDayOfMonth")
                .containsKey("repaymentFrequencyType");
    }

    @Test
    void keepsOutAFieldSaidNotTakenWhenLaterSaidMandatoryAndLeavesOutTheOptionalOnes() {
        final CreateTries tries = tries(fields(field("firstDay", "integer", "10"),
                field("secondDay", "integer", "25")));
        tries.after(failed(400, "The parameter firstDay is not supported."));
        tries.after(failed(400, MANDATORY));
        final Map<String, String> body = tries.after(failed(400, MANDATORY)).getBody();

        assertThat(body).doesNotContainKeys("firstDay", "secondDay");
    }

    // A create made without a field the application said it doesn't take ends holding it, with what was sent: a field
    // the document lists that the application rejects
    @Test
    void endsAMadeCreateHoldingTheFieldsItWasSaidNotToTake() {
        final CreateTries tries = tries(fields(field("capitalizedIncomeType.code", "string", "FEE"),
                field("name", "string", "Rent")));
        tries.after(failed(400, NOT_SUPPORTED));

        assertThat(tries.after(TryOutcome.builder().status(200).madeIn("m_product").build()).getNotTaken())
                .containsExactly(new NotTaken("capitalizedIncomeType.code", "FEE", NOT_SUPPORTED));
    }
}
