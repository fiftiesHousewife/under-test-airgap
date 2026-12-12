package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A field the document gives no example of, as a group's active flag or an office's opening date
class NoExampleTest {

    @Test
    void sendsATrueOrFalseFieldWithNoExampleTrue() {
        assertThat(tries(fields(field("active", "boolean", null))).body()).containsEntry("active", "true");
    }

    @Test
    void sendsADateFieldWithNoExampleTheRunsDateInThePatternTheBodyHolds() {
        assertThat(tries(fields(field("openingDate", "date", null))).body())
                .containsEntry("openingDate", "11 December 2026");
    }

    @Test
    void sendsATrueOrFalseFieldASentenceIsAboutTheOtherValue() {
        final CreateTries tries = tries(fields(field("isBaseLendingRate", "boolean", null)));

        assertThat(tries.after(TryOutcome.builder().status(400).text("The parameter `isBaseLendingRate` cannot be"
                + " true when no rate is").build()).getBody()).containsEntry("isBaseLendingRate", "false");
    }

    @Test
    void sendsATextFieldWithNoExampleTheRunsDateWhenAFailureQuotesItsMarker() {
        final CreateTries tries = tries(fields(field("activationDate", "string", null)));
        final String text = "The parameter date (" + tries.body().get("activationDate") + ") format is invalid";

        assertThat(tries.after(TryOutcome.builder().status(400).text(text).build()).getBody())
                .containsEntry("activationDate", "11 December 2026");
    }

    @Test
    void changesEachFieldAWordNamesTheTopOf() {
        final CreateTries tries = tries(fields(field("datatables.registeredTableName", "string", null)));
        final String marker = tries.body().get("datatables.registeredTableName");

        assertThat(tries.after(failed(400, "registeredTableName and data parameters must be present in each list items"
                + " in datatables")).getBody()).doesNotContainEntry("datatables.registeredTableName", marker);
    }

    @Test
    void leavesOutATextFieldSentTheRunsDateWhenASentenceIsAboutItAgain() {
        final CreateTries tries = tries(fields(field("reportSubType", "string", null)));
        final String text = "The parameter `reportSubType` cannot also be provided when `reportType` is Table";
        tries.after(TryOutcome.builder().status(400).text(text).build());

        assertThat(tries.after(TryOutcome.builder().status(400).text(text).build()).getBody())
                .doesNotContainKey("reportSubType");
    }

    @Test
    void sendsANumberFieldWithNoExampleOneWhenASentenceIsAboutItsMarker() {
        final CreateTries tries = tries(fields(field("chargeAppliesTo", "integer", null)));

        assertThat(tries.after(failed(400, "The parameter 'chargeAppliesTo' is not one of the supported values"))
                .getBody()).containsEntry("chargeAppliesTo", "1");
    }
}
