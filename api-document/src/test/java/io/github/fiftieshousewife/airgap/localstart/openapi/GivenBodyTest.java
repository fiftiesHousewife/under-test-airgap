package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A create the settings give a body, by its method and the end of its path, sends that body as given, nested values
// and fields the document doesn't list included, and takes only its address's values; every other operation, the same
// path's other methods among them, keeps its document's body
class GivenBodyTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {"
            + "\"/api/v1/products\": {\"post\": {\"parameters\": [{\"name\": \"tenant\", \"in\": \"query\","
            + " \"schema\": {\"type\": \"string\"}}], \"requestBody\": {\"content\": {\"application/json\":"
            + " {\"schema\": {\"type\": \"object\", \"properties\": {\"name\": {\"type\": \"string\"},"
            + " \"fixedLength\": {\"type\": \"integer\"}}}}}}},"
            + " \"get\": {}},"
            + "\"/api/v1/orders\": {\"post\": {\"requestBody\": {\"content\": {\"application/json\": {\"schema\":"
            + " {\"type\": \"object\", \"properties\": {\"note\": {\"type\": \"string\"}}}}}}}}}}";

    @Test
    void sendsTheBodyTheSettingsGiveACreateAndKeepsOnlyItsAddresssValues() throws IOException {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Standard");
        body.put("charts", Collections.singletonList(Collections.singletonMap("rate", 5)));
        final List<Operation> applied = GivenBody.applied(operations(),
                Collections.singletonMap("POST /v1/products", body));
        final Operation products = named(applied, "POST /api/v1/products");
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("tenant", "default");
        values.put("name", "ignored");
        assertAll(
                () -> assertThat(products.fields()).containsOnlyKeys("tenant"),
                () -> assertThat(products.sent(values).getBody())
                        .isEqualTo("{\"name\":\"Standard\",\"charts\":[{\"rate\":5}]}"),
                () -> assertThat(products.sent(values).getUrl().getQuery()).isEqualTo("tenant=default"),
                () -> assertThat(named(applied, "GET /api/v1/products").fields()).isEmpty(),
                () -> assertThat(named(applied, "POST /api/v1/orders").fields()).containsOnlyKeys("note"));
    }

    @Test
    void leavesEveryOperationAsTheDocumentGivesItWhenTheSettingsGiveNoBody() throws IOException {
        assertThat(GivenBody.applied(operations(), Collections.emptyMap())).extracting(Operation::fields)
                .containsExactlyElementsOf(operations().stream().map(Operation::fields).collect(Collectors.toList()));
    }

    private static Operation named(final List<Operation> operations, final String key) {
        return operations.stream().filter(operation -> operation.key().equals(key)).findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    private static List<Operation> operations() throws IOException {
        return ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/"));
    }
}
