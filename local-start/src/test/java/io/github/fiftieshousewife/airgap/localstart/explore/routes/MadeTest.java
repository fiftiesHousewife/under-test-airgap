package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A request that deletes, or sets a password, names only an id the explorer made for its resource, not a row that was
// there, such as its own user, nor one a response named in passing; and each route under a collection is offered the
// ids made there first, newest first. A row a 2xx to a delete removed is offered no more; a delete the application
// rejects names the next row made, while other routes are offered the row still.
class MadeTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/users\": {\"post\": {}},"
            + " \"/users/{userId}\": {\"delete\": {\"parameters\": [{\"name\": \"userId\", \"in\": \"path\"}]}}}}";

    private static final String CODES = "{\"openapi\": \"3.0.3\", \"paths\": {\"/codes\": {\"post\": {}},"
            + " \"/codes/{codeId}\": {\"delete\": {\"parameters\": [{\"name\": \"codeId\", \"in\": \"path\"}]},"
            + " \"get\": {\"parameters\": [{\"name\": \"codeId\", \"in\": \"path\"}]}}}}";

    private static Page answered(final String path, final String body) throws IOException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, body);
    }

    @Test
    void deletesOnlyWhatTheExplorerMade() throws IOException {
        final List<Operation> operations = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/"));
        final Route create = Requests.of(operations.get(0), Collections.emptySet());
        final Route delete = Requests.of(operations.get(1), Collections.emptySet());
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(route("GET"), answered("/users", "{\"id\": 1}"), Collections.emptyList());
        final boolean readyBefore = candidates.isReady(delete);
        final String before = candidates.forTry(delete).get("userId");
        candidates.harvest(new Route("POST", URI.create("http://localhost:8080/clients").toURL()),
                answered("/clients", "{\"id\": 7, \"userId\": 1}"), Collections.emptyList());
        final String inPassing = candidates.forTry(delete).get("userId");
        candidates.harvest(create, answered("/users", "{\"id\": 4}"), Collections.emptyList());
        assertAll(
                () -> assertThat(readyBefore).isFalse(),
                () -> assertThat(before).isEqualTo("airgap"),
                () -> assertThat(inPassing).isEqualTo("airgap"),
                () -> assertThat(candidates.isReady(delete)).isTrue(),
                () -> assertThat(candidates.forTry(delete)).containsEntry("userId", "4"));
    }

    private static Route route(final String method) throws IOException {
        return new Route(method, URI.create("http://localhost:8080/users").toURL());
    }

    @Test
    void setsAPasswordOnlyOnWhatTheExplorerMade() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/users/{userId}\": {\"put\": {"
                + "\"parameters\": [{\"name\": \"userId\", \"in\": \"path\"}, {\"name\": \"password\", \"in\":"
                + " \"query\"}]}}, \"/offices/{officeId}\": {\"put\": {\"parameters\": [{\"name\": \"officeId\","
                + " \"in\": \"path\"}]}}}}";
        final List<Operation> operations = ApiDocument.operations(document, Urls.of("http://localhost:8080/"));
        final Route user = Requests.of(operations.get(0), Collections.emptySet());
        final Route office = Requests.of(operations.get(1), Collections.emptySet());
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(route("GET"), answered("/users", "{\"id\": 1, \"officeId\": 1}"),
                Collections.emptyList());
        assertAll(
                () -> assertThat(candidates.isReady(user)).isFalse(),
                () -> assertThat(candidates.isReady(office)).isTrue());
    }

    @Test
    void offersEachRouteUnderACollectionTheIdsMadeThereFirstNewestFirst() throws IOException {
        final List<Operation> operations = ApiDocument.operations(CODES, Urls.of("http://localhost:8080/"));
        final Route create = Requests.of(operations.get(0), Collections.emptySet());
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(route("GET"), answered("/codes", "[{\"id\": 1}, {\"id\": 2}, {\"id\": 3},"
                + " {\"id\": 4}, {\"id\": 5}, {\"id\": 6}]"), Collections.emptyList());
        candidates.harvest(create, answered("/codes", "{\"id\": 28}"), Collections.emptyList());
        candidates.harvest(create, answered("/codes", "{\"id\": 29}"), Collections.emptyList());
        assertAll(
                () -> assertThat(candidates.forTry(Requests.of(operations.get(1), Collections.emptySet())))
                        .containsEntry("codeId", "29"),
                () -> assertThat(candidates.forTry(Requests.of(operations.get(2), Collections.emptySet())))
                        .containsEntry("codeId", "29"));
    }

    @Test
    void offersARowADeleteRemovedToNoRouteAgain() throws IOException {
        assertThat(offeredAfterDeleting29(answered("/codes/29", ""))).containsExactly("28", "28");
    }

    // As for a row another refers to, or one in a state the application doesn't delete
    @Test
    void deletesTheNextRowMadeOnceADeleteIsRejectedAndOffersOtherRoutesTheRowStill() throws IOException {
        assertThat(offeredAfterDeleting29(new Page(URI.create("http://localhost:8080/codes/29").toURL(), 403,
                "{\"errors\": [{\"developerMessage\": \"Code with identifier 29 cannot be deleted as it is in use.\","
                        + " \"parameterName\": \"id\"}]}"))).containsExactly("28", "29");
    }

    // Codes 28 and 29 made, then a delete of 29 responded to: the code the delete is offered next, then the get
    private static List<String> offeredAfterDeleting29(final Page response) throws IOException {
        final List<Operation> operations = ApiDocument.operations(CODES, Urls.of("http://localhost:8080/"));
        final Route create = routeOf(operations, "POST");
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(create, answered("/codes", "{\"id\": 28}"), Collections.emptyList());
        candidates.harvest(create, answered("/codes", "{\"id\": 29}"), Collections.emptyList());
        candidates.correctionsIn(routeOf(operations, "DELETE"), response, Collections.singletonMap("codeId", "29"));
        return Arrays.asList(candidates.forTry(routeOf(operations, "DELETE")).get("codeId"),
                candidates.forTry(routeOf(operations, "GET")).get("codeId"));
    }

    private static Route routeOf(final List<Operation> operations, final String method) {
        return Requests.of(operations.stream().filter(operation -> method.equals(operation.getMethod())).findFirst()
                .orElseThrow(IllegalStateException::new), Collections.emptySet());
    }
}
