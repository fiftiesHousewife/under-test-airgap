package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// The values a field is sent that come from no response: fillers of its type, one value for a form's password inputs,
// its unique value marker, which follows the type of its input, never its name, and is sent in the try that changes
// the field alone (a marker probe); and, until the registry replaces them, the names a response may give its value
// under
// A name's words are split at a change of case, between letters and digits and at anything else, and matched whole:
// add is not in address, nor ban in bank, nor back in feedback. A route's path and button say whether it deletes,
// which waits until every other route has been tried, and whether it deletes, locks or creates, which the settings'
// values are kept from.
class FieldNamesTest {
    private static final Set<String> VERBS = new HashSet<>(Arrays.asList("add", "ban", "back", "delete"));

    private static Route route(final String method, final String path) throws MalformedURLException {
        return new Route(method, URI.create("http://localhost:8080" + path).toURL());
    }

    @Test
    void namesWhereAnAnswerMayGiveAFieldsValue() {
        assertAll(
                () -> assertThat(FieldNames.alike("staff.orderId")).containsExactly("staff.orderid", "orderid", "id"),
                () -> assertThat(FieldNames.alike("paid")).containsExactly("paid", "paid"));
    }

    @Test
    void confirmsAFormsLastPasswordAndEmailInputsWithTheOnesBefore() throws MalformedURLException {
        final Route form = route("POST", "/account");
        form.addInput("current", "", "password");
        form.addInput("chosen", "", "password");
        form.addInput("again", "", "password");
        form.addInput("address", "", "email");
        form.addInput("addressAgain", "", "email");
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("current", "a");
        values.put("chosen", "b");
        values.put("again", "x");
        values.put("address", "c");
        values.put("addressAgain", "y");
        FieldNames.paired(values, form, "addressAgain");
        assertThat(values).containsExactly(entry("current", "a"), entry("chosen", "b"), entry("again", "b"),
                entry("address", "c"), entry("addressAgain", "y"));
    }

    @Test
    void fillsANumberOrABooleanOnlyWithValuesOfItsType() {
        assertAll(
                () -> assertThat(FieldNames.fillersFor("integer")).containsExactly("1"),
                () -> assertThat(FieldNames.fillersFor("boolean")).containsExactly("true", "false"),
                () -> assertThat(FieldNames.fillersFor("string")).contains("airgap"),
                () -> assertThat(FieldNames.isEdge("airgap")).isTrue(),
                () -> assertThat(FieldNames.isEdge("A-17")).isFalse());
    }

    @Test
    void givesAFieldWithNothingBetterTheUniqueValueMarkerItsInputTakesWhateverItsName() throws MalformedURLException {
        final Route form = route("POST", "/owners/new");
        form.addInput("telephone", "", "tel");
        form.addInput("contact", "", "email");
        form.addInput("hotelName", "", "text");
        assertThat(CandidatesTest.of(Collections.emptyMap()).forTry(form))
                .hasEntrySatisfying("telephone", value -> assertThat(value).matches("\\d+"))
                .hasEntrySatisfying("contact", value -> assertThat(value).endsWith("@example.invalid"))
                .hasEntrySatisfying("hotelName", value -> assertThat(UniqueValueMarkers.isMarker(value)).isTrue());
    }

    @Test
    void sendsAFieldsExampleFirstAndItsUniqueValueMarkerWhenItIsChangedAlone() throws MalformedURLException {
        final Route form = route("POST", "/api/loans");
        form.addField("dateFormat", "dd MMMM yyyy");
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Map<String, String> best = candidates.forTry(form);
        form.tried(0, 200);
        assertAll(
                () -> assertThat(best).containsEntry("dateFormat", "dd MMMM yyyy"),
                () -> assertThat(UniqueValueMarkers.isMarker(candidates.forTry(form).get("dateFormat"))).isTrue());
    }

    private static Route pressing(final String path, final String button) throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        return button.isEmpty() ? route : route.pressing(button, Collections.singletonMap(button, "x"));
    }

    @Test
    void splitsANameIntoWordsAndMatchesThemWhole() {
        assertAll(
                () -> assertThat(Words.of("/userDelete2.do")).containsExactly("user", "delete", "2", "do"),
                () -> assertThat(Words.of("XMLHttp_request")).containsExactly("xmlhttp", "request"),
                () -> assertThat(Words.saysAny("/bank/address-book.jsp", VERBS)).isFalse(),
                () -> assertThat(Words.saysAny("sendFeedback", VERBS)).isFalse(),
                () -> assertThat(Words.saysAny("/user-delete.jsp", VERBS)).isTrue(),
                () -> assertThat(Words.saysAny("AddUser", VERBS)).isTrue());
    }

    @Test
    void saysWhatARouteDoesByItsPathAndButton() throws MalformedURLException {
        assertAll(
                () -> assertThat(Words.destroys(pressing("/orders.jsp", "removeLine"))).isTrue(),
                () -> assertThat(Words.destroys(pressing("/order-delete.jsp", ""))).isTrue(),
                () -> assertThat(Words.destroys(pressing("/user-lock.jsp", ""))).isFalse(),
                () -> assertThat(Words.notForSettings(pressing("/user-lock.jsp", ""))).isTrue(),
                () -> assertThat(Words.notForSettings(pressing("/users.jsp", "create"))).isTrue(),
                () -> assertThat(Words.notForSettings(pressing("/user-edit.jsp", "save"))).isFalse(),
                () -> assertThat(Words.notForSettings(pressing("/block-list.jsp", ""))).isFalse());
    }
}
