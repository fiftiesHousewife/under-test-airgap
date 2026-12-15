package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class FieldFormatsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.1\", \"paths\": {\"/moves\":"
            + " {\"post\": {\"parameters\": [{\"name\": \"on\", \"in\": \"query\", \"schema\":"
            + " {\"type\": \"string\", \"format\": \"date\"}}], \"requestBody\": {\"content\":"
            + " {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\": {\"movedAt\":"
            + " {\"type\": \"string\", \"format\": \"date-time\"}, \"reason\": {\"type\": \"string\","
            + " \"format\": \"uuid\"}, \"mail\": {\"type\": \"string\", \"format\": \"email\"},"
            + " \"price\": {\"type\": \"string\", \"format\": \"currency\"}, \"code\": {\"type\":"
            + " \"string\", \"format\": \"int-code\"},"
            + " \"primary\": {\"type\": [\"boolean\", \"null\"]}, \"endDate\":"
            + " {\"type\": [\"string\", \"null\"], \"format\": \"date\"}}}}}}}}}}";

    @Test
    void typesByFormatAndANullableValueByItsOtherType() throws IOException {
        final Operation operation = ApiDocument.operations(DOCUMENT,
                Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.typeOf("on")).isEqualTo("date"),
                () -> assertThat(operation.typeOf("movedAt")).isEqualTo("date-time"),
                () -> assertThat(operation.typeOf("reason")).isEqualTo("uuid"),
                () -> assertThat(operation.typeOf("mail")).isEqualTo("email"),
                () -> assertThat(operation.typeOf("price")).isEqualTo("currency"),
                () -> assertThat(operation.typeOf("code")).isEqualTo("string"),
                () -> assertThat(operation.typeOf("primary")).isEqualTo("boolean"),
                () -> assertThat(operation.typeOf("endDate")).isEqualTo("date"));
    }
}
