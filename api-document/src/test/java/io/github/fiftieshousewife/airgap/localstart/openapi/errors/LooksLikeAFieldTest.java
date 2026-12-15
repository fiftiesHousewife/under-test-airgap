package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LooksLikeAFieldTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/orders\": {\"post\": {}}}}";

    private static Map<String, String> sent() {
        return Collections.emptyMap();
    }

    // An object of lists that isn't errors, a request's path, an error's own name and ASP.NET Core's $ for the whole
    // body name no field
    @Test
    void readsNoFieldFromWhatOnlyLooksLikeOne() throws IOException {
        final Operation operation = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(Rejections.toSend(operation, "{\"message\": \"bad\", \"details\":"
                        + " {\"allowedValues\": [\"A\", \"B\"]}}", sent())).isEmpty(),
                () -> assertThat(Rejections.toSend(operation, "{\"error\": {\"status\": 400, \"message\":"
                        + " \"Validation failed\", \"path\": \"/api/orders\"}}", sent())).isEmpty(),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"name\": \"ValidationError\","
                        + " \"message\": \"bad\"}]}", sent())).isEmpty(),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": {\"$\": [\"The JSON value could not"
                        + " be converted.\"]}}", sent())).isEmpty());
    }
}
