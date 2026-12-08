package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// An upload, which takes only multipart, is left out; in an API that takes JSON, a POST the document gives no body is
// sent an empty JSON object, since an empty form reads to such an application as no body at all
class JsonApiTest {

    @Test
    void leavesOutAnUploadAndSendsAnEmptyJsonObjectToAWriteGivenNoBody() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\"}}}}}},"
                + " \"/clients/{id}/images\": {\"post\": {\"requestBody\": {\"content\": {\"multipart/form-data\":"
                + " {\"schema\": {\"type\": \"object\"}}}}}},"
                + " \"/jobs/run\": {\"post\": {}}}}";
        final List<Operation> operations = ApiDocument.operations(document, Urls.of("http://localhost:8080/"));
        final Sent run = operations.get(operations.size() - 1).sent(Collections.emptyMap());
        assertAll(
                () -> assertThat(operations).extracting(Operation::key)
                        .containsExactly("POST /clients", "POST /jobs/run"),
                () -> assertThat(run.getBody()).isEqualTo("{}"),
                () -> assertThat(run.getContentType()).isEqualTo("application/json"));
    }
}
