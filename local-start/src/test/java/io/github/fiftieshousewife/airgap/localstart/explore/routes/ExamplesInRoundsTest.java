package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The first round sends the required fields alone; a body field the document gives only an example for is sent with
// the other examples in every other round's first try from the second, since an API can ask for fields it doesn't
// name; one a response moved to its own turn, as a field it can't take beside another, or one of several holding an id
// that names no row, is left out of those rounds, with the rest of its item of an array or object
class ExamplesInRoundsTest {

    private static Page responding(final Route route, final int status, final String body) {
        return new Page(route.getUrl(), status, body);
    }

    private static Route routeOf(final String document) throws IOException {
        return Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }

    // The first try that sends the examples, after the tries of the route's first round, which send the required
    // fields alone
    private static Map<String, String> firstExampleTry(final Route route, final Candidates candidates) {
        for (int at = 0; at <= route.getFields().size(); at++) {
            route.tried(0, 400);
        }
        return candidates.forTry(route);
    }

    @Test
    void sendsTheRequiredFieldsAloneFirstThenTheExamplesTogetherInEveryOtherRound() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"required\":"
                + " [\"officeId\"], \"properties\": {\"officeId\": {\"type\": \"integer\", \"example\": 1},"
                + " \"firstname\": {\"type\": \"string\", \"example\": \"Ada\"}}}}}}}}}}";
        final Route route = routeOf(document);
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final List<Map<String, String>> tries = new ArrayList<>();
        for (int at = 0; at < 4; at++) {
            tries.add(candidates.forTry(route));
            route.tried(0, 400);
        }
        assertAll(
                () -> assertThat(tries.get(0)).containsOnlyKeys("officeId"),
                () -> assertThat(tries.get(3)).containsEntry("officeId", "1").containsEntry("firstname", "Ada"));
    }

    @Test
    void leavesOutOfTheExampleRoundsAFieldAResponseMovedToItsOwnTurn() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/glaccounts\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\":"
                + " {\"name\": {\"type\": \"string\", \"example\": \"Cash\"}, \"fullname\": {\"type\": \"string\","
                + " \"example\": \"Ada\"}, \"parentId\": {\"type\": \"integer\", \"example\": 1}, \"usage\":"
                + " {\"type\": \"integer\", \"example\": 1}}}}}}}}}}";
        final Route route = routeOf(document);
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Map<String, String> first = firstExampleTry(route, candidates);
        candidates.correctionsIn(route, responding(route, 400, "{\"errors\": [{\"parameterName\":"
                + " \"fullname\", \"developerMessage\": \"The parameter `fullname` cannot also be provided\"}]}"),
                first);
        candidates.correctionsIn(route, responding(route, 404, "{\"developerMessage\": \"General Ledger"
                + " account with identifier 1 does not exist\"}"), first);
        assertAll(
                () -> assertThat(first).containsKeys("name", "fullname", "parentId", "usage"),
                () -> assertThat(candidates.forTry(route)).containsOnlyKeys("name"));
    }

    @Test
    void sendsAPathParameterEveryTimeEvenWhenItHoldsAMissingRowsId() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/adhocquery/{adHocId}\": {\"put\":"
                + " {\"parameters\": [{\"name\": \"adHocId\", \"in\": \"path\", \"required\": true, \"schema\":"
                + " {\"type\": \"integer\", \"example\": 1}}], \"requestBody\": {\"content\": {\"application/json\":"
                + " {\"schema\": {\"type\": \"object\", \"properties\": {\"usage\": {\"type\": \"integer\","
                + " \"example\": 1}}}}}}}}}}";
        final Route route = routeOf(document);
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Map<String, String> first = candidates.forTry(route);
        candidates.correctionsIn(route, responding(route, 404, "{\"developerMessage\": \"AdHoc with"
                + " identifier " + first.get("adHocId") + " does not exist\"}"), first);
        assertThat(candidates.forTry(route)).containsKey("adHocId");
    }

    @Test
    void sendsAFieldOnceRequiredAndLeavesOutOfTheExampleRoundsAnyOtherA400Names() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/glaccounts\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\":"
                + " {\"type\": {\"type\": \"integer\", \"example\": 1}, \"tables\": {\"type\": \"string\","
                + " \"example\": \"x\"}, \"name\": {\"type\": \"string\", \"example\": \"Cash\"}}}}}}}}}}";
        final Route route = routeOf(document);
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Map<String, String> first = firstExampleTry(route, candidates);
        candidates.correctionsIn(route, responding(route, 404, "{\"developerMessage\": \"Account with"
                + " identifier 1 does not exist\"}"), first);
        route.tried(0, 404);
        final Map<String, String> second = candidates.forTry(route);
        candidates.correctionsIn(route, responding(route, 400, "{\"errors\": [{\"parameterName\":"
                + " \"tables\", \"developerMessage\": \"registeredTableName and data must be present in tables\"},"
                + " {\"parameterName\": \"type\", \"developerMessage\": \"The parameter `type` is mandatory\"}]}"),
                second);
        assertThat(candidates.forTry(route)).containsOnlyKeys("type", "name");
    }

    @Test
    void leavesOutOfTheExampleRoundsTheRestOfAnItemWhoseIdNamesNoRow() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/loans\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\":"
                + " {\"name\": {\"type\": \"string\", \"example\": \"Car\"}, \"charges\": {\"type\": \"array\","
                + " \"items\": {\"type\": \"object\", \"properties\": {\"chargeId\": {\"type\": \"integer\","
                + " \"example\": 1}, \"dueDate\": {\"type\": \"string\", \"example\": \"x\"}}}}}}}}}}}}}";
        final Route route = routeOf(document);
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Map<String, String> first = firstExampleTry(route, candidates);
        candidates.correctionsIn(route, responding(route, 404, "{\"developerMessage\": \"Charge with"
                + " identifier 1 does not exist\"}"), first);
        assertAll(
                () -> assertThat(first).containsKeys("name", "charges.chargeId", "charges.dueDate"),
                () -> assertThat(candidates.forTry(route)).containsOnlyKeys("name"));
    }
}
