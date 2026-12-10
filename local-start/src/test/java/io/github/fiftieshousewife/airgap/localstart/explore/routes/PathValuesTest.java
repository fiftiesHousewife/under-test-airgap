package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

// A field in an operation's path takes only a value the application gave, such as the id a list or a create responded
// with: the operation waits until one is given, and then sends only ids given, never a guess or an empty value
class PathValuesTest {

    @Test
    void waitsForAnIdTheApplicationGaveAndSendsIdsGivenThenItsUniqueValueMarker() throws IOException {
        final Route route = clientNotes();
        final Candidates candidates = new Candidates(Collections.emptyMap());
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
        final Candidates candidates = new Candidates(Collections.emptyMap(), name -> Optional.empty(),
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
        final Candidates candidates = new Candidates(Collections.emptyMap());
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
        assertThat(new Candidates(Collections.singletonMap("clientId", "7")).isReady(route)).isFalse();
    }

    @Test
    void sendsANumericPathPartOnlyANumberAResponseGave() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/notes\": {\"get\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\", \"schema\":"
                + " {\"type\": \"integer\"}}]}}}}";
        final Route route = Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
        final Candidates candidates = new Candidates(Collections.emptyMap());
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
}
