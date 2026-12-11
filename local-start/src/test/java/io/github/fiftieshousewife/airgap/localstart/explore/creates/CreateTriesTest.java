package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each rule of a create's tries, on the failures a lending application's loan create gives
class CreateTriesTest {

    @Test
    void sendsEachTextOrNumberFieldItsMarkerFirstAndEachDateTheRunsDateWrittenAsItsExample() {
        final Map<String, String> first = tries(fields()).body();

        assertAll(
                () -> assertThat(first.get("submittedOnDate")).isEqualTo("11 December 2026"),
                () -> assertThat(UniqueValueMarkers.isMarker(first.get("productId"))).isTrue(),
                () -> assertThat(UniqueValueMarkers.isMarker(first.get("dateFormat"))).isTrue(),
                () -> assertThat(first).doesNotContainKey("enableDownPayment"));
    }

    @Test
    void sendsAMarkerLookedUpByAReferredColumnTheIdOfARowOfThatTable() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("productId");

        assertThat(tries.after(failed(404, "Loan product with identifier " + marker + " does not exist",
                reference("m_product_loan", marker))).getBody()).containsEntry("productId", "1");
    }

    @Test
    void leavesOutAnOptionalFieldWhoseTableHoldsNoRow() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("groupId");

        assertThat(tries.after(failed(404, "Group with identifier " + marker + " does not exist",
                reference("m_group", marker))).getBody()).doesNotContainKey("groupId");
    }

    @Test
    void waitsOnTheTableOfARequiredFieldWhoseTableHoldsNoRow() {
        final Map<String, Field> fields = fields(Field.builder().name("groupId").type("integer").required(true)
                .build());
        final CreateTries tries = tries(fields);
        final Next next = tries.after(failed(404, "", reference("m_group", tries.body().get("groupId"))));

        assertAll(
                () -> assertThat(next.getStep()).isEqualTo(Next.Step.WAIT),
                () -> assertThat(next.getText()).isEqualTo("m_group"));
    }

    @Test
    void waitsOnTheLookupOfAFieldLeftOutThatAFailureThenSaysIsMandatory() {
        final CreateTries tries = tries(fields());
        tries.after(failed(404, "", reference("m_group", tries.body().get("groupId"))));
        final Next next = tries.after(failed(400, "The parameter `groupId` is mandatory."));

        assertThat(next.getWaitingOn().getTable()).isEqualTo("m_group");
    }

    @Test
    void keepsAMarkerLookedUpByAColumnNoKeyRefersToWhenItSendsOnlyTheFieldsShownToWork() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("externalId");
        final Next next = tries.after(failed(403, "The Loan can not override the downpayment properties",
                Lookup.builder().table("m_loan").column("external_id").value(marker).build()));

        assertAll(
                () -> assertThat(next.getBody()).containsEntry("externalId", marker)
                        .containsEntry("submittedOnDate", "11 December 2026"),
                () -> assertThat(next.getBody()).doesNotContainKeys("productId", "locale"));
    }

    @Test
    void sendsAFieldWhoseMarkerAFailureQuotesItsExampleThenLeavesItOut() {
        final CreateTries tries = tries(fields());
        final String text = "The parameter `locale` has an invalid language value " + tries.body().get("locale");
        final Next example = tries.after(failed(400, text));
        final Next leftOut = tries.after(failed(400, "The parameter `locale` has an invalid language value en_GB"));

        assertAll(
                () -> assertThat(example.getBody()).containsEntry("locale", "en_GB"),
                () -> assertThat(leftOut.getBody()).doesNotContainKey("locale"));
    }

    @Test
    void changesOnlyTheFieldASentenceIsAboutAndTheMarkersItQuotes() {
        final CreateTries tries = tries(fields());
        final Next next = tries.after(failed(400, "The parameter `submittedOnDate` is invalid based on the dateFormat:"
                + " `" + tries.body().get("dateFormat") + "` and locale: `en` provided"));

        assertThat(next.getBody()).containsEntry("dateFormat", "dd MMMM yyyy")
                .containsEntry("submittedOnDate", "11 December 2026").containsKey("locale");
    }

    @Test
    void changesTheFirstOfTwoFieldsASentenceNames() {
        final CreateTries tries = tries(fields(field("fullname", "string", "Client of group"),
                field("firstname", "string", "Client_FirstName")));
        final String firstname = tries.body().get("firstname");
        final Next next = tries.after(failed(400, "{\"developerMessage\": \"The parameter `fullname` cannot also be"
                + " provided when `firstname` is populated.\", \"code\": \"fullname.not.with.firstname\","
                + " \"args\": [{\"value\": \"" + firstname + "\"}]}"));

        assertThat(next.getBody()).containsEntry("fullname", "Client of group").containsEntry("firstname", firstname);
    }

    @Test
    void changesEachFieldAWordNamesTheTopOf() {
        final CreateTries tries = tries(fields(field("datatables.registeredTableName", "string", null)));

        assertThat(tries.after(failed(400, "registeredTableName and data parameters must be present in each list items"
                + " in datatables")).getBody()).doesNotContainKey("datatables.registeredTableName");
    }

    @Test
    void addsAFieldAFailureMentionsThatWasNotSentWithItsExample() {
        assertThat(tries(fields()).after(failed(400, "The parameter `enableDownPayment` is mandatory.")).getBody())
                .containsEntry("enableDownPayment", "false");
    }

    @Test
    void endsTheTriesWhenAFailureChangesNothingAfterSendingOnlyTheFieldsShownToWork() {
        final CreateTries tries = tries(fields());
        final String rule = "The Loan can not override the downpayment properties";
        final Next fallBack = tries.after(failed(403, rule));
        final Next stopped = tries.after(failed(403, rule));

        assertAll(
                () -> assertThat(fallBack.getStep()).isEqualTo(Next.Step.SEND),
                () -> assertThat(stopped.getStep()).isEqualTo(Next.Step.STOPPED),
                () -> assertThat(stopped.getText()).isEqualTo(rule));
    }

    @Test
    void endsWithARowMadeAtA2xx() {
        final Next made = tries(fields()).after(TryOutcome.builder().status(200).madeIn("m_loan").build());

        assertAll(
                () -> assertThat(made.getStep()).isEqualTo(Next.Step.MADE),
                () -> assertThat(made.getText()).isEqualTo("m_loan"));
    }
}
