package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Collections;
import java.util.Locale;
import org.junit.jupiter.api.Test;

// A body that is one string of free text is sent as its text, as a framework reads a body it binds to a String, quotes
// and all; a date, a UUID or one of a fixed set is sent as JSON, which the server parses
class OneStringBodyTest {

    @Test
    void sendsABodyThatIsOneStringAsItsText() throws IOException {
        assertThat(sent("email", "ada@example.invalid")).isEqualTo("ada@example.invalid");
    }

    @Test
    void sendsAStringTheServerParsesAsJson() throws IOException {
        assertThat(sent("date", "2030-01-31")).isEqualTo("\"2030-01-31\"");
    }

    private static String sent(final String format, final String value) throws IOException {
        final String document = String.format(Locale.ROOT, "{\"openapi\": \"3.0.3\", \"paths\": {\"/one\": {\"put\":"
                + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"string\","
                + " \"format\": \"%s\"}}}}}}}}", format);
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        final String field = operation.fields().keySet().iterator().next();
        return operation.sent(Collections.singletonMap(field, value)).getBody();
    }
}
