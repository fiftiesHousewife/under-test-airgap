package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

// A field in an operation's path takes only a value the application gave, such as the id a list or a create responded
// with: the operation waits until one is given, and then sends only ids given, not a guess or an empty value. An id
// made under a parent's id is sent with that parent's id until the parent is deleted
class PathValuesTest {

    private static final String CHARGES = "{\"openapi\": \"3.0.3\", \"paths\": {"
            + "\"/loans/{loanId}\": {\"delete\": {\"parameters\": [{\"name\": \"loanId\", \"in\": \"path\"}]}},"
            + " \"/loans/{loanId}/charges\": {\"post\": {\"parameters\": [{\"name\": \"loanId\", \"in\": \"path\"}]}},"
            + " \"/loans/{loanId}/charges/{chargeId}\": {\"get\": {\"parameters\": [{\"name\": \"loanId\","
            + " \"in\": \"path\"}, {\"name\": \"chargeId\", \"in\": \"path\"}]}}}}";

    private static Page ok(final String path, final String body) throws IOException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, body);
    }

    // loanAndCharge: the loan's id the charge was posted under, then the charge's id
    private static void made(final Candidates candidates, final Route create, final String... loanAndCharge)
            throws IOException {
        final Page page = ok(String.format(Locale.ROOT, "/loans/%s/charges", loanAndCharge[0]),
                String.format(Locale.ROOT, "{\"id\": %s}", loanAndCharge[1]));
        candidates.correctionsIn(create, page, Collections.singletonMap("loanId", loanAndCharge[0]));
        candidates.harvest(create, page, Collections.emptyList());
    }

    @Test
    void waitsForAnIdTheApplicationGaveAndSendsIdsGivenThenItsUniqueValueMarker() throws IOException {
        final Route route = clientNotes();
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final boolean readyBefore = candidates.isReady(route);
        candidates.harvest(route, new Page(URI.create("http://localhost:8080/clients").toURL(), 200, "{\"id\": 7}"),
                Collections.emptyList());
        final Set<String> sent = new TreeSet<>();
        for (int tries = 0; tries < 12; tries++) {
            sent.add(candidates.forTry(route).get("clientId"));
            route.tried(0, 200);
        }
        assertAll(
                () -> assertThat(readyBefore).isFalse(),
                () -> assertThat(candidates.isReady(route)).isTrue(),
                () -> assertThat(sent).hasSize(2).contains("7").anyMatch(UniqueValueMarkers::isMarker));
    }

    @Test
    void sendsTheValuesGivenWhileNoRowHoldsOneInTheColumnItWasLookedUpByThenTheNewestRowsFirst() throws IOException {
        final Route route = clientNotes();
        final Map<String, List<String>> rows = new HashMap<>();
        rows.put(route.key() + " clientId", new ArrayList<>());
        final Candidates candidates = new Candidates(Collections.emptyMap(), ignoredName -> Optional.empty(),
                (endpoint, field) -> Optional.ofNullable(rows.get(endpoint + " " + field)));
        candidates.harvest(route, new Page(URI.create("http://localhost:8080/clients").toURL(), 200, "{\"id\": 7}"),
                Collections.emptyList());
        final String withNoRow = candidates.forTry(route).get("clientId");
        rows.get(route.key() + " clientId").addAll(Arrays.asList("12", "4"));
        assertAll(
                () -> assertThat(withNoRow).isEqualTo("7"),
                () -> assertThat(candidates.isReady(route)).isTrue(),
                () -> assertThat(candidates.forTry(route)).containsEntry("clientId", "12"));
    }

    @Test
    void sendsAPathPartsMarkerFirstInItsOwnTurn() throws IOException {
        final Route route = clientNotes();
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(route, new Page(URI.create("http://localhost:8080/clients").toURL(), 200, "{\"id\": 7}"),
                Collections.emptyList());
        candidates.forTry(route);
        route.tried(0, 200);
        assertThat(candidates.forTry(route).get("clientId")).matches(UniqueValueMarkers::isMarker);
    }

    @Test
    void waitsWhenTheOnlyValueForAPathIsTheSettingsOwnOnARouteThatRegisters() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/register\": {\"post\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\"}]}}}}";
        final Route route = Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
        assertThat(CandidatesTest.of(Collections.singletonMap("clientId", "7")).isReady(route)).isFalse();
    }

    @Test
    void sendsANumericPathPartOnlyANumberAResponseGave() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/notes\": {\"get\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\", \"schema\":"
                + " {\"type\": \"integer\"}}]}}}}";
        final Route route = Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        candidates.harvest(route, new Page(URI.create("http://localhost:8080/info").toURL(), 200,
                "{\"git\": {\"commit\": {\"id\": \"c3b860c\"}}}"), Collections.emptyList());
        final Set<String> sent = new TreeSet<>();
        for (int tries = 0; tries < 6; tries++) {
            sent.add(candidates.forTry(route).get("clientId"));
            route.tried(0, 200);
        }
        assertThat(sent).doesNotContain("c3b860c");
    }

    private static Route clientNotes() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/notes\": {\"get\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\"}]}}}}";
        return Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }

    @Test
    void sendsAChildWithTheParentItWasMadeUnderUntilTheParentIsDeleted() throws IOException {
        final List<Operation> operations = ApiDocument.operations(CHARGES, Urls.of("http://localhost:8080/"));
        final Route delete = Requests.of(operations.get(0), Collections.emptySet());
        final Route create = Requests.of(operations.get(1), Collections.emptySet());
        final Route read = Requests.of(operations.get(2), Collections.emptySet());
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        made(candidates, create, "9", "6");
        made(candidates, create, "11", "7");
        final Map<String, String> newest = candidates.forTry(read);
        candidates.correctionsIn(delete, ok("/loans/11", "{}"), Collections.singletonMap("loanId", "11"));
        final Map<String, String> afterDelete = candidates.forTry(read);
        assertAll(
                () -> assertThat(newest).containsEntry("chargeId", "7").containsEntry("loanId", "11"),
                () -> assertThat(afterDelete).containsEntry("chargeId", "6").containsEntry("loanId", "9"));
    }
}
