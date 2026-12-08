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
// differently, so a test couldn't send what the explorer did.
class PathValuesTest {

    @Test
    void neverSendsAnEmptyValueInAPath() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients/{clientId}/notes\": {\"get\":"
                + " {\"parameters\": [{\"name\": \"clientId\", \"in\": \"path\"}]}}}}";
        final Route route = Requests.of(ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
        final Candidates candidates = new Candidates(Collections.emptyMap());
        final List<String> sent = new ArrayList<>();
        for (int tries = 0; tries < 12; tries++) {
            sent.add(candidates.forTry(route).get("clientId"));
            route.tried(0, 400);
        }
        assertThat(sent).doesNotContain("").contains("airgap");
    }
}
