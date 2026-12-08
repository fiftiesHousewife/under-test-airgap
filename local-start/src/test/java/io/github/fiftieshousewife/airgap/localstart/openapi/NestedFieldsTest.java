package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A nested property is a field of its own, named by its path from the body, so it never takes the value of a
// property of the same name elsewhere, as an object of booleans named for the fields they let a user override does
class NestedFieldsTest {

    @Test
    void namesANestedFieldByItsPathAndGivesEachItsOwnExample() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/products\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\": {"
                + "\"amortizationType\": {\"type\": \"integer\", \"example\": 1}, \"allowAttributeOverrides\":"
                + " {\"type\": \"object\", \"properties\": {\"amortizationType\": {\"type\": \"boolean\","
                + " \"example\": true}}}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        final Map<String, String> fields = operation.fields();
        assertAll(
                () -> assertThat(fields).containsEntry("amortizationType", "1")
                        .containsEntry("allowAttributeOverrides.amortizationType", "true"),
                () -> assertThat(operation.sent(fields).getBody()).isEqualTo("{\"amortizationType\":1,"
                        + "\"allowAttributeOverrides\":{\"amortizationType\":true}}"));
    }
}
