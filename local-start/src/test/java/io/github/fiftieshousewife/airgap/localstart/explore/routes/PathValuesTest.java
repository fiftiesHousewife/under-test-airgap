package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A field in an operation's path is never sent empty, which would leave a // in the address, one HTTP clients send
// differently, so a test couldn't send what the explorer did; not even once every other value is struck off.
class PathValuesTest {

    @Test
    void neverSendsAnEmptyValueInAPath() throws IOException {
        final Route route = clientNotes();
        final Candidates candidates = new Candidates(Collections.emptyMap());
        final List<String> sent = new ArrayList<>();
        for (int tries = 0; tries < 12; tries++) {
            sent.add(candidates.forTry(route).get("clientId"));
            route.tried(0, 400);
        }
        assertThat(sent).doesNotContain("").contains("airgap");
    }

    // Even once a 404 has struck off every value it sent, saying each names no row
    @Test
    void neverSendsAnEmptyValueInAPathOnceEveryOtherIsStruckOff() throws IOException {
        final Route route = clientNotes();
        final Candidates candidates = new Candidates(Collections.emptyMap());
        final List<String> sent = new ArrayList<>();
        for (int tries = 0; tries < 30; tries++) {
            final String value = candidates.forTry(route).get("clientId");
            sent.add(value);
            candidates.learnedFrom(route, new Page(route.getUrl(), 404, "{\"developerMessage\": \"Client with"
                    + " identifier " + value + " does not exist\"}"), Collections.singletonMap("clientId", value));
            route.tried(0, 404);
        }
        assertThat(sent).doesNotContain("");
    }

    private static Route clientNotes() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/notes\": {\"get\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\"}]}}}}";
        return Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }
}
