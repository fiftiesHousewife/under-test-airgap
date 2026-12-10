package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.ScriptedApi.Rule;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// Each create an API's other operations need, its operation as its document describes it, answered by a server that
// applies the rules the real application applied and responds with the bodies it recorded: the explorer gets a 2xx
// within a few rounds of the operation's fields
class CreatesReachA2xxTest {

    private static final int MOST = 60;
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final Pattern DIGIT = Pattern.compile("[1-9]");
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2}(_[A-Z]{2})?");

    private static boolean has(final Map<String, String> sent, final String field) {
        return !sent.getOrDefault(field, "").isEmpty();
    }

    private static boolean sentAny(final Map<String, String> sent, final String prefix) {
        return sent.keySet().stream().anyMatch(name -> name.startsWith(prefix));
    }

    @Test
    void createsAClientWhoseNameIsEitherWholeOrInPartsAndWhoseOptionalIdsNameRowsThatArentThere() throws IOException {
        final ScriptedApi api = new ScriptedApi("clients");
        api.lookedUp("officeId", "1");
        assertThat(api.triesUntilA2xx(ScriptedApi.server("{\"officeId\": 1, \"clientId\": 7, \"resourceId\": 7}",
                new Rule(sent -> named(sent) && has(sent, "fullname"), 400, "clients-names-and-full-name"),
                new Rule(sent -> !named(sent) && !has(sent, "fullname"), 400, "clients-no-name"),
                new Rule(sent -> sentAny(sent, "datatables"), 400, "clients-datatables"),
                new Rule(sent -> !has(sent, "officeId"), 400, "groups-office-required"),
                new Rule(sent -> !"1".equals(sent.get("officeId")), 404, "groups-office-missing"),
                new Rule(sent -> has(sent, "groupId"), 404, "clients-group-missing"),
                new Rule(sent -> has(sent, "clientTypeId"), 404, "clients-client-type-missing"),
                new Rule(sent -> has(sent, "savingsProductId"), 404, "clients-savings-product-missing")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    // An example asks for a field the application rejects whenever it is sent: the required fields alone reach a 2xx
    @Test
    void reachesA2xxWithTheRequiredFieldsBeforeAnExampleMakesAFieldItRejectsRequired() throws IOException {
        final ScriptedApi api = new ScriptedApi("loanproducts");
        final AtomicInteger examples = new AtomicInteger();
        assertThat(api.triesUntilA2xx(sent -> sent.size() > 1 && examples.getAndIncrement() == 0
                ? ScriptedApi.recorded(400, "loanproducts-day-of-month-blank", sent)
                : ScriptedApi.server("{\"resourceId\": 1}",
                        new Rule(each -> each.containsKey("firstRepaymentDayOfMonth") && each.containsKey("minimumGap"),
                                400, "loanproducts-day-of-month-and-gap-not-supported"),
                        new Rule(each -> each.containsKey("firstRepaymentDayOfMonth"), 400,
                                "loanproducts-day-of-month-not-supported")).apply(sent), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    private static boolean named(final Map<String, String> sent) {
        return has(sent, "firstname") || has(sent, "middlename") || has(sent, "lastname");
    }

    @Test
    void createsAnAccountWhoseTypeAndUsageAreNumberedChoicesAndWhoseParentAndTagAreOptional() throws IOException {
        final ScriptedApi api = new ScriptedApi("glaccounts");
        assertThat(api.triesUntilA2xx(ScriptedApi.server("{\"resourceId\": 3}",
                new Rule(sent -> !has(sent, "name") || !has(sent, "glCode"), 400,
                        "glaccounts-name-and-code-mandatory"),
                new Rule(sent -> !has(sent, "type"), 400, "glaccounts-type-mandatory"),
                new Rule(sent -> !inRange(sent.get("type"), 5), 400, "glaccounts-type-range"),
                new Rule(sent -> has(sent, "usage") && !inRange(sent.get("usage"), 2), 400, "glaccounts-usage-range"),
                new Rule(sent -> has(sent, "parentId"), 404, "glaccounts-parent-missing"),
                new Rule(sent -> has(sent, "tagId"), 404, "glaccounts-tag-missing"),
                new Rule(sent -> !has(sent, "usage"), 403, "glaccounts-usage-null")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    private static boolean inRange(final String value, final int most) {
        return DIGIT.matcher(value).matches() && Integer.parseInt(value) <= most;
    }

    @Test
    void createsAnOfficeUnderOneThatIsThere() throws IOException {
        final ScriptedApi api = new ScriptedApi("offices");
        final Rule missing = new Rule(sent -> !has(sent, "parentId"), 400, "offices-parent-mandatory");
        assertThat(api.triesUntilA2xx(sent -> {
            api.lookedUp("parentId", "1");
            return ScriptedApi.server("{\"officeId\": 2, \"resourceId\": 2}", missing,
                    new Rule(each -> !"1".equals(each.get("parentId")), 404, "offices-parent-missing")).apply(sent);
        }, MOST)).anyMatch(outcome -> outcome.startsWith("2"));
    }

    // The application fails with a 500 on a data table entry it can't fill, and names a locale it can't read by the
    // value sent, so the explorer leaves the optional entry out and sends a field of that name never
    @Test
    void createsAGroupInAnOfficeThatIsThere() throws IOException {
        final ScriptedApi api = new ScriptedApi("groups");
        api.lookedUp("officeId", "1");
        final List<String> outcomes = api.triesUntilA2xx(ScriptedApi.server("{\"officeId\": 1, \"groupId\": 4}",
                new Rule(sent -> !NUMBER.matcher(sent.getOrDefault("officeId", "")).matches(), 400,
                        "groups-office-required"),
                new Rule(sent -> !"1".equals(sent.get("officeId")), 404, "groups-office-missing"),
                new Rule(sent -> sent.containsKey("datatables.registeredTableName"), 500, "groups-server-error"),
                new Rule(sent -> !LOCALE.matcher(sent.getOrDefault("locale", "en")).matches(), 400,
                        "groups-locale-invalid")), MOST);
        assertThat(outcomes).anyMatch(outcome -> outcome.startsWith("2"));
    }

    @Test
    void sendsAFieldTheDocumentRequiresInEveryTryAfterA404NamesItsRowMissing() throws IOException {
        final ScriptedApi api = new ScriptedApi("groups");
        final List<String> outcomes = api.triesUntilA2xx(sent -> ScriptedApi.recorded(has(sent, "officeId") ? 404
                : 400, has(sent, "officeId") ? "groups-office-missing" : "groups-office-required", sent), 6);
        assertThat(outcomes).noneMatch(outcome -> outcome.contains("office-id-required"));
    }

    @Test
    void sendsNoFieldA404NamesThatTheDocumentLeavesOut() throws IOException {
        final ScriptedApi api = new ScriptedApi("glaccounts");
        final List<String> outcomes = api.triesUntilA2xx(ScriptedApi.server("{}",
                new Rule(sent -> sent.containsKey("id"), 400, "glaccounts-type-mandatory"),
                new Rule(sent -> true, 404, "glaccounts-parent-missing")), 6);
        assertThat(outcomes).noneMatch(outcome -> outcome.startsWith("400"));
    }

    // A document gives this operation's body only as a string, and the application reads a JSON object: it responds
    // to a string with a 400 for JSON it can't read, or with a 500, and the explorer sends an object from the next try
    @Test
    void sendsAJsonObjectWhereTheDocumentGivesOnlyAStringOnceTheApplicationFailsToReadOne() throws IOException {
        final ScriptedApi unreadable = new ScriptedApi("provisioningcategory");
        final ScriptedApi failing = new ScriptedApi("provisioningcategory");
        assertAll(
                () -> assertThat(unreadable.triesUntilA2xx(readingAnObject(unreadable, 400,
                        "provisioningcategory-string-body"), MOST))
                        .containsExactly("400 error.msg.invalid.request.body", "201 "),
                () -> assertThat(failing.triesUntilA2xx(readingAnObject(failing, 500,
                        "provisioningcategory-server-error"), MOST)).containsExactly("500 ", "201 "));
    }

    private static Function<Map<String, String>, Page> readingAnObject(final ScriptedApi api, final int status,
            final String recorded) {
        return sent -> api.bodySent(sent).startsWith("{") ? ScriptedApi.created("{\"resourceId\": 1}")
                : ScriptedApi.recorded(status, recorded, sent);
    }
}
