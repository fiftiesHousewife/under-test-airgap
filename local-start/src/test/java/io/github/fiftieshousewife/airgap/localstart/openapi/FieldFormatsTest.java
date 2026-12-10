package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class FieldFormatsTest {

    @Test
    void typesADateOrADateAndTimeByItsFormat() throws IOException {
        final Operation operation = ApiDocument.operations("{\"openapi\": \"3.0.1\", \"paths\": {\"/moves\":"
                + " {\"post\": {\"parameters\": [{\"name\": \"on\", \"in\": \"query\", \"schema\":"
                + " {\"type\": \"string\", \"format\": \"date\"}}], \"requestBody\": {\"content\":"
                + " {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\": {\"movedAt\":"
                + " {\"type\": \"string\", \"format\": \"date-time\"}, \"reason\": {\"type\": \"string\","
                + " \"format\": \"uuid\"}}}}}}}}}}", Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.typeOf("on")).isEqualTo("date"),
                () -> assertThat(operation.typeOf("movedAt")).isEqualTo("date-time"),
                () -> assertThat(operation.typeOf("reason")).isEqualTo("string"));
    }
}
