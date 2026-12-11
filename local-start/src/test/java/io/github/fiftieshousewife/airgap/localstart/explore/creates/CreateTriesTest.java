package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Each rule of a create's tries, on the failures a lending application's loan create gives
class CreateTriesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final Map<String, String> ROWS = Collections.singletonMap("m_product_loan", "1");

    private static Field field(final String name, final String type, final String example) {
        return Field.builder().name(name).type(type).example(example).build();
    }

    private static Map<String, Field> fields(final Field... extra) {
        final List<Field> all = Arrays.asList(field("productId", "integer", null), field("groupId", "integer", null),
                field("externalId", "string", null), field("locale", "string", "en_GB"),
                field("dateFormat", "string", "dd MMMM yyyy"), field("submittedOnDate", "string", "20 September 2011"),
                field("enableDownPayment", "boolean", "false"));
        final Map<String, Field> byName = new LinkedHashMap<>();
        all.forEach(each -> byName.put(each.getName(), each));
        Arrays.stream(extra).forEach(each -> byName.put(each.getName(), each));
        return byName;
    }

    private static CreateTries tries(final Map<String, Field> fields) {
        return new CreateTries(fields, lookup -> Optional.ofNullable(ROWS.get(lookup.getTable())),
                new FirstBodies(new UniqueValueMarkers(), TODAY).of("POST /loans", fields.values()));
    }

    private static TryOutcome failed(final int status, final String text, final Lookup... lookups) {
        return TryOutcome.builder().status(status).text(text).lookups(Arrays.asList(lookups)).build();
    }

    private static Lookup reference(final String table, final String value) {
        return Lookup.builder().table(table).column("id").value(value).referred(true).build();
    }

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
