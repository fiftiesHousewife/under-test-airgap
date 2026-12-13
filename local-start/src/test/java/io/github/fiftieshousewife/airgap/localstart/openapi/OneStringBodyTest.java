package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class OneStringBodyTest {

    // A body that is one string is sent as its text, as a framework reads a body it binds to a string, quotes and all
    @Test
    void sendsABodyThatIsOneStringAsItsText() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/reset\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"string\", \"format\":"
                + " \"email\"}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        final String field = operation.fields().keySet().iterator().next();

        assertThat(operation.sent(Collections.singletonMap(field, "ada@example.invalid")).getBody())
                .isEqualTo("ada@example.invalid");
    }
}
