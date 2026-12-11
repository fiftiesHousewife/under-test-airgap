package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

// An id made under a parent's id, a charge posted to /loans/11/charges, is sent with that parent's id, as an
// application checks the charge in the path belongs to the loan in the path; once the parent is deleted, the ids made
// under it are offered no more
class MadeUnderAParentTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {"
            + "\"/loans/{loanId}\": {\"delete\": {\"parameters\": [{\"name\": \"loanId\", \"in\": \"path\"}]}},"
            + " \"/loans/{loanId}/charges\": {\"post\": {\"parameters\": [{\"name\": \"loanId\", \"in\": \"path\"}]}},"
            + " \"/loans/{loanId}/charges/{chargeId}\": {\"get\": {\"parameters\": [{\"name\": \"loanId\","
            + " \"in\": \"path\"}, {\"name\": \"chargeId\", \"in\": \"path\"}]}}}}";

    private final Candidates candidates = new Candidates(Collections.emptyMap());

    private static Page ok(final String path, final String body) throws IOException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, body);
    }

    private void made(final Route create, final String loan, final String charge) throws IOException {
        final Page page = ok(String.format(Locale.ROOT, "/loans/%s/charges", loan),
                String.format(Locale.ROOT, "{\"id\": %s}", charge));
        candidates.correctionsIn(create, page, Collections.singletonMap("loanId", loan));
        candidates.harvest(create, page, Collections.emptyList());
    }

    @Test
    void sendsAChildWithTheParentItWasMadeUnderUntilTheParentIsDeleted() throws IOException {
        final List<Operation> operations = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/"));
        final Route delete = Requests.of(operations.get(0), Collections.emptySet());
        final Route create = Requests.of(operations.get(1), Collections.emptySet());
        final Route read = Requests.of(operations.get(2), Collections.emptySet());
        made(create, "9", "6");
        made(create, "11", "7");
        final Map<String, String> newest = candidates.forTry(read);
        candidates.correctionsIn(delete, ok("/loans/11", "{}"), Collections.singletonMap("loanId", "11"));
        final Map<String, String> afterDelete = candidates.forTry(read);
        assertAll(
                () -> assertThat(newest).containsEntry("chargeId", "7").containsEntry("loanId", "11"),
                () -> assertThat(afterDelete).containsEntry("chargeId", "6").containsEntry("loanId", "9"));
    }
}
