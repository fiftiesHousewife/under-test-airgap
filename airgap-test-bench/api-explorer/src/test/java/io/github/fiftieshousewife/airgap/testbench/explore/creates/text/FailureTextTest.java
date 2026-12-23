package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The fields a lending application's failures are about, and the fields they name
class FailureTextTest {

    private static final List<String> FIELDS = Arrays.asList("startDate", "dateFormat", "locale", "officeId",
            "active");
    private static final String NEEDS_FORMAT = "{\"developerMessage\": \"The parameter `startDate` requires a"
            + " `dateFormat` parameter to be passed with it.\", \"code\": \"startDate.requires.dateFormat\"}";

    @Test
    void readsANestedFieldNamedByItsLastPart() {
        assertThat(FailureText.named("The parameter 'fromDate' is mandatory",
                Collections.singletonList("ratePeriods.fromDate"))).containsExactly("ratePeriods.fromDate");
    }

    // A name written in snake case is read as its words, as a message written for a database column's name is
    @Test
    void readsAFieldNamedInSnakeCase() {
        assertThat(FailureText.named("In case 'standard-strategy' payment strategy, payment_allocation must not"
                + " be provided", Arrays.asList("paymentAllocation.transactionType",
                        "transactionProcessingStrategyCode")))
                .containsExactly("paymentAllocation.transactionType");
    }

    @Test
    void readsAFieldNamedByItsWords() {
        assertThat(FailureText.named("Office ID is required. Active flag is required.", FIELDS))
                .containsExactly("officeId", "active");
    }

    @Test
    void readsTheFirstFieldASentenceNamesAsItsSubjectAndEveryFieldItNames() {
        assertAll(
                () -> assertThat(FailureText.subjects(NEEDS_FORMAT, FIELDS)).containsExactly("startDate"),
                () -> assertThat(FailureText.named(NEEDS_FORMAT, FIELDS)).containsExactly("startDate", "dateFormat"));
    }

    @Test
    void readsAsTheSubjectAFieldWhoseLeadingWordsASentenceSpellsOutBeforeOneItSpellsOutInFull() {
        assertThat(FailureText.subjects("Repayments rescheduled date should be before from date or after to date.",
                Arrays.asList("fromDate", "toDate", "repaymentsRescheduledTo")))
                .containsExactly("repaymentsRescheduledTo");
    }

    @Test
    void readsANestedFieldByAPlainWordAsItsLastPartOnlyWhereTheSentenceQuotesIt() {
        final List<String> nested = Arrays.asList("capitalizedIncomeType.value", "datatables.name");
        assertAll(
                () -> assertThat(FailureText.named("Cannot invoke 'getAsBoolean()' because the return value of"
                        + " 'getAsJsonPrimitive(String)' is null", nested)).isEmpty(),
                () -> assertThat(FailureText.named("The parameter `name` is mandatory", nested))
                        .containsExactly("datatables.name"));
    }

    @Test
    void readsAMessageCodeOfDottedWordsAsWords() {
        final String code = FailureText.codesAsWords("Failed data validation due to: "
                + "cannot.enable.delinquency.start.type.without.delinquency.bucket.");

        assertThat(FailureText.subjects(code, Arrays.asList("delinquencyBucketId", "delinquencyStartType")))
                .containsExactly("delinquencyStartType");
    }

    // "with name AssetAccountTags" gives another thing's name: the field name isn't what the sentence is about
    @Test
    void readsNoSubjectFromAFieldWordThatLabelsAnotherThingsValue() {
        assertThat(FailureText.subjects("Code value with identifier 10 does not exist for a code with name "
                + "AssetAccountTags", Arrays.asList("name", "tagId", "glCode"))).isEmpty();
    }

    // A JPA provider's exception on a broken foreign key: the database's description of the key and the INSERT name
    // columns, not fields the request lacked
    @Test
    void readsNoFieldFromTheSqlOrTheKeyInAnExceptionsMessage() {
        final String thrown = "could not execute batch [Referential integrity constraint violation: "
                + "\"fk_note__client_id: public.note FOREIGN KEY(client_id) REFERENCES public.client(id) "
                + "(CAST(4964129 AS BIGINT))\"; SQL statement:\ninsert into note (amount,client_id,date,id) "
                + "values (?,?,?,?) [23506-252]] [insert into note (amount,client_id,date,id) values (?,?,?,?)]";

        assertThat(FailureText.named(FailureText.asProse(thrown), Arrays.asList("id", "date", "client.id")))
                .isEmpty();
    }

    // A field named in full is the one meant, though nested fields end in the same name; a word after "parameter" is a
    // name whatever its case
    @Test
    void namesTheFieldNamedInFullAndTheWordAfterParameterAsANestedFieldsLastPart() {
        final List<String> names = Arrays.asList("glAccountId", "credits[0].glAccountId", "definitions[0].id",
                "definitions[0].minAge");

        assertAll(
                () -> assertThat(FailureText.notTaken("The parameter glAccountId is not supported.", names))
                        .containsExactly("glAccountId"),
                () -> assertThat(FailureText.notTaken("The parameter id is not supported.", names))
                        .containsExactly("definitions[0].id"));
    }

    @Test
    @DisplayName("A response listing each error with the parameter it is for names every field it lists")
    void readsEachFieldAResponseListsAsAnErrorsParameter() {
        final String response = "{\"errors\":[{\"field\":\"itemCount\",\"text\":\"The"
                + " parameter `itemCount` must be between 1 and 1.\"},{\"field\":\"firstDayOfMonth\","
                + "\"text\":\"only.weekly\"}]}";
        assertThat(FailureText.named(response, Arrays.asList("itemCount", "firstDayOfMonth", "secondDayOfMonth")))
                .containsExactlyInAnyOrder("itemCount", "firstDayOfMonth");
    }

    @Test
    @DisplayName("A key of the response's JSON names no field, though a field has its name")
    void readsNoFieldFromAKey() {
        assertThat(FailureText.named("{\"status\":400,\"error\":\"Bad Request\"}", Arrays.asList("status", "error")))
                .isEmpty();
    }
}
