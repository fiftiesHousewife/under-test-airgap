package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DocumentMismatchesTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.1\", \"info\": {\"title\": \"offices\","
            + " \"version\": \"1\"}, \"paths\": {\"/offices\": {\"post\": {\"requestBody\": {\"content\":"
            + " {\"application/json\": {\"schema\": {\"type\": \"object\", \"required\": [\"name\"],"
            + " \"properties\": {\"name\": {\"type\": \"string\"}, \"parentId\": {\"type\": \"integer\"}}}}}}}}}}";
    private static final String PARENT_MANDATORY = "{\"httpStatusCode\": \"400\", \"errors\": [{\"developerMessage\":"
            + " \"The parameter 'parentId' is mandatory\", \"parameterName\": \"parentId\"}]}";
    private static final String NAME_MANDATORY = "{\"httpStatusCode\": \"400\", \"errors\": [{\"developerMessage\":"
            + " \"The parameter 'name' is mandatory\", \"parameterName\": \"name\"}]}";

    @Test
    void listsAFieldTheDocumentMarksOptionalThatA400NamedAsMissing() throws IOException {
        assertThat(DocumentMismatches.in(Collections.singletonList(rejected(PARENT_MANDATORY, true))))
                .isEqualTo(Collections.singletonMap("POST /offices", Collections.singletonList("parentId")));
    }

    @Test
    void listsNoFieldTheDocumentRequires() throws IOException {
        assertThat(DocumentMismatches.in(Collections.singletonList(rejected(NAME_MANDATORY, true)))).isEmpty();
    }

    @Test
    void listsNoFieldOfAnOperationNoDocumentDescribes() throws IOException {
        assertThat(DocumentMismatches.in(Collections.singletonList(rejected(PARENT_MANDATORY, false)))).isEmpty();
    }

    private static Route rejected(final String body, final boolean described) throws IOException {
        final URL base = Urls.of("http://localhost:8080/");
        final List<Operation> operations = ApiDocument.operations(DOCUMENT, base);
        final Route route = Requests.of(operations.get(0).toBuilder().described(described).build(),
                Collections.emptySet());
        final Candidates candidates = new Candidates(Collections.emptyMap(), ignoredName -> Optional.empty(),
                SqlFacts.NONE);
        final Map<String, String> sent = candidates.forTry(route);
        candidates.correctionsIn(route, new Page(base, 400, body), sent);
        return route;
    }
}
