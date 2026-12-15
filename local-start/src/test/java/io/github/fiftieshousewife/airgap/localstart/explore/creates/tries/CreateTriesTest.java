package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each rule of a create's tries, on the failures a lending application's loan create gives
class CreateTriesTest {

    @Test
    void sendsEachFieldItsExampleFirstEachDateTheRunsDateAndAFieldWithNoExampleItsMarker() {
        final Map<String, String> first = tries(fields()).body();

        assertAll(
                () -> assertThat(first.get("submittedOnDate")).isEqualTo("11 December 2026"),
                () -> assertThat(first).containsEntry("locale", "en_GB").containsEntry("enableDownPayment", "false"),
                () -> assertThat(UniqueValueMarkers.isMarker(first.get("productId"))).isTrue());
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
    void asksForARowOfTheTableOfARequiredFieldWhoseTableHoldsNoRow() {
        final Map<String, Field> fields = fields(Field.builder().name("groupId").type("integer").required(true)
                .build());
        final CreateTries tries = tries(fields);
        final Next next = tries.after(failed(404, "", reference("m_group", tries.body().get("groupId"))));

        assertAll(
                () -> assertThat(next.getStep()).isEqualTo(Next.Step.NEEDS_ROW),
                () -> assertThat(next.getText()).isEqualTo("m_group"));
    }

    @Test
    void asksForARowForTheLookupOfAFieldLeftOutThatAFailureThenSaysIsMandatory() {
        final CreateTries tries = tries(fields());
        tries.after(failed(404, "", reference("m_group", tries.body().get("groupId"))));
        final Next next = tries.after(failed(400, "The parameter `groupId` is mandatory."));

        assertThat(next.getNeeded().getTable()).isEqualTo("m_group");
    }

    @Test
    void keepsAMarkerLookedUpByAColumnNoKeyRefersToWhenItSendsOnlyTheFieldsShownToWork() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("externalId");
        final Next next = tries.after(failed(403, "The Loan can not override the downpayment properties",
                Lookup.builder().table("m_loan").column("external_id").value(marker).build()));

        assertAll(
                () -> assertThat(next.getBody()).containsEntry("externalId", marker).containsEntry("locale", "en_GB"),
                () -> assertThat(next.getBody()).doesNotContainKeys("productId", "groupId"));
    }

    @Test
    void changesAFieldWhoseMarkerAFailureQuotesAndLeavesOutOneWhoseExampleASentenceIsAbout() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("externalId");
        final Next quoted = tries.after(failed(400, "The value " + marker + " is not valid"));
        final Next leftOut = tries.after(failed(400, "The parameter `locale` has an invalid language value en_GB"));

        assertAll(
                () -> assertThat(quoted.getBody()).doesNotContainEntry("externalId", marker),
                () -> assertThat(leftOut.getBody()).doesNotContainKey("locale"));
    }

    @Test
    void changesOnlyTheFieldASentenceIsAboutAndTheMarkersItQuotes() {
        final CreateTries tries = tries(fields());
        final Next next = tries.after(failed(400, "The parameter `submittedOnDate` is invalid based on the dateFormat:"
                + " `" + tries.body().get("dateFormat") + "` and locale: `en` provided"));

        assertThat(next.getBody()).containsEntry("dateFormat", "dd MMMM yyyy")
                .containsEntry("submittedOnDate", "18 December 2026").containsKey("locale");
    }

    @Test
    void changesTheFirstOfTwoFieldsASentenceNames() {
        final CreateTries tries = tries(fields(field("fullname", "string", "Client of group"),
                field("firstname", "string", "Client_FirstName")));
        final Next next = tries.after(failed(400, "{\"developerMessage\": \"The parameter `fullname` cannot also be"
                + " provided when `firstname` is populated.\", \"code\": \"fullname.not.with.firstname\","
                + " \"args\": [{\"value\": \"Client_FirstName\"}]}"));

        assertThat(next.getBody()).doesNotContainKey("fullname").containsEntry("firstname", "Client_FirstName");
    }

    @Test
    void sendsAFieldLeftOutItsMarkerAgainWhenAFailureSaysItIsMandatory() {
        final CreateTries tries = tries(fields());
        final String marker = tries.body().get("productId");
        tries.after(failed(403, "The Loan can not override the downpayment properties"));

        assertThat(tries.after(failed(400, "The parameter `productId` is mandatory.")).getBody())
                .containsEntry("productId", marker);
    }

    @Test
    void endsTheTriesWhenAFailureChangesNothingAfterSendingTheFieldsShownToWorkThenOnlyTheRequiredOnes() {
        final CreateTries tries = tries(fields(Field.builder().name("name").type("string").example("A loan")
                .required(true).build()));
        final String rule = "The Loan can not override the downpayment properties";
        tries.after(failed(403, rule));
        final Next required = tries.after(failed(403, rule));
        final Next stopped = tries.after(failed(403, rule));

        assertAll(
                () -> assertThat(required.getBody()).containsOnlyKeys("name"),
                () -> assertThat(stopped.getStep()).isEqualTo(Next.Step.FAILED),
                () -> assertThat(stopped.getText()).isEqualTo(rule));
    }

    @Test
    void endsWithARowMadeAtA2xx() {
        final Next made = tries(fields()).after(TryOutcome.builder().status(200).madeIn("m_loan").build());

        assertAll(
                () -> assertThat(made.getStep()).isEqualTo(Next.Step.SUCCEEDED),
                () -> assertThat(made.getText()).isEqualTo("m_loan"));
    }
}
