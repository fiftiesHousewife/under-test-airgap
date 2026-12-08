package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// An API document, OpenAPI 3 or Swagger 2, is read for each operation: its address below the server that is a path on
// this application, or its basePath; its values in the path, query, headers and body, a $ref followed, allOf merged
// and a schema that refers to itself sent empty; and the request each makes from values given: the path's filled, a
// query's or a header's sent only if given, the body as JSON in each value's type, or as a form; an upload sends none.
class ApiDocumentTest {

    private static final URL BASE = url("http://localhost:8080/");

    private static URL url(final String address) {
        try {
            return Urls.of(address);
        } catch (IOException wrong) {
            throw new UncheckedIOException(wrong);
        }
    }

    private static String text(final String name) {
        try (InputStream in = ApiDocumentTest.class.getResourceAsStream(name);
                Scanner all = new Scanner(in, StandardCharsets.UTF_8.name())) {
            return all.useDelimiter("\\A").next();
        } catch (IOException wrong) {
            throw new UncheckedIOException(wrong);
        }
    }

    private static Map<String, Operation> read(final String name) throws IOException {
        final List<Operation> operations = ApiDocument.operations(text(name), BASE);
        return operations.stream().collect(Collectors.toMap(Operation::key, each -> each, (one, other) -> one,
                LinkedHashMap::new));
    }

    @Test
    void readsEachOperationOfAnOpenApiDocument() throws IOException {
        final Map<String, Operation> operations = read("openapi-3.json");
        final Operation get = operations.get("GET /shop/api/orders/{orderId}");
        assertAll(
                () -> assertThat(operations.keySet()).containsExactly("GET /shop/api/orders/{orderId}",
                        "PUT /shop/api/orders/{orderId}", "POST /shop/api/orders/{orderId}/note",
                        "POST /shop/api/orders/{orderId}/scan"),
                () -> assertThat(get.getTag()).isEqualTo("Orders"),
                () -> assertThat(get.getSummary()).isEqualTo("Retrieve an order"),
                () -> assertThat(get.fields()).containsExactly(entry("orderId", ""), entry("fields", "all"),
                        entry("X-Trace", "")),
                () -> assertThat(get.isInPath("orderId")).isTrue(),
                () -> assertThat(get.isOptional("fields")).isTrue(),
                () -> assertThat(get.isOptional("X-Trace")).isFalse(),
                () -> assertThat(ApiDocument.isOne(text("openapi-3.json"))).isTrue(),
                () -> assertThat(ApiDocument.isOne("{\"rows\": []}")).isFalse());
    }

    private static Map.Entry<String, String> entry(final String name, final String value) {
        return new AbstractMap.SimpleImmutableEntry<>(name, value);
    }

    @Test
    void makesEachRequestFromTheValuesGiven() throws IOException {
        final Map<String, Operation> operations = read("openapi-3.json");
        final Map<String, String> values = orderValues();
        final Sent get = operations.get("GET /shop/api/orders/{orderId}").sent(values);
        final Sent put = operations.get("PUT /shop/api/orders/{orderId}").sent(values);
        final Sent note = operations.get("POST /shop/api/orders/{orderId}/note").sent(values);
        final Sent scan = operations.get("POST /shop/api/orders/{orderId}/scan").sent(values);
        assertAll(
                () -> assertThat(get.getUrl()).hasToString("http://localhost:8080/shop/api/orders/7%20a"),
                () -> assertThat(get.getHeaders()).containsOnlyKeys("X-Trace"),
                () -> assertThat(get.getContentType()).isEmpty(),
                () -> assertThat(put.getBody()).isEqualTo("{\"customer\":\"Ada\",\"paid\":true,\"total\":12.5,"
                        + "\"lines\":[{\"quantity\":\"two\"}]}"),
                () -> assertThat(put.getContentType()).isEqualTo("application/json"),
                () -> assertThat(note.getBody()).isEqualTo("text=late"),
                () -> assertThat(note.getContentType()).isEqualTo("application/x-www-form-urlencoded"),
                () -> assertThat(scan.getBody()).isEmpty(),
                () -> assertThat(scan.getContentType()).isEqualTo("application/x-www-form-urlencoded"),
                () -> assertThat(get.getContentType()).isEmpty());
    }

    private static Map<String, String> orderValues() {
        final Map<String, String> values = new HashMap<>();
        values.put("orderId", "7 a");
        values.put("X-Trace", "t");
        values.put("customer", "Ada");
        values.put("paid", "true");
        values.put("total", "12.5");
        values.put("quantity", "two");
        values.put("text", "late");
        return values;
    }

    @Test
    void readsASwaggerDocument() throws IOException {
        final Map<String, Operation> operations = read("swagger-2.json");
        final Map<String, String> values = new HashMap<>();
        values.put("owner", "Ada");
        values.put("id", "a1");
        values.put("reason", "moved");
        values.put("limit", "20");
        assertAll(
                () -> assertThat(operations.get("POST /legacy/accounts").fields()).containsOnlyKeys("owner"),
                () -> assertThat(operations.get("POST /legacy/accounts").sent(values).getBody())
                        .isEqualTo("{\"owner\":\"Ada\"}"),
                () -> assertThat(operations.get("GET /legacy/accounts").sent(values).getUrl())
                        .hasToString("http://localhost:8080/legacy/accounts?limit=20"),
                () -> assertThat(operations.get("GET /legacy/accounts").fields()).containsEntry("limit", "20"),
                () -> assertThat(operations.get("POST /legacy/accounts/{id}/close").sent(values).getBody())
                        .isEqualTo("reason=moved"));
    }

    // A header the HTTP client sets itself, which an API document may list, is not a field
    @Test
    void leavesOutAnObjectOrArrayThatHoldsNoValueAndAHeaderTheClientSets() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/criteria\": {\"post\": {\"parameters\":"
                + " [{\"name\": \"Content-Length\", \"in\": \"header\"}], \"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\": {"
                + "\"name\": {\"type\": \"string\"}, \"mappingOptions\": {\"type\": \"object\", \"properties\":"
                + " {\"code\": {\"type\": \"string\"}}}, \"charges\": {\"type\": \"array\", \"items\":"
                + " {\"type\": \"object\", \"properties\": {\"id\": {\"type\": \"integer\"}}}}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.sent(Collections.singletonMap("name", "Ada")).getBody())
                        .isEqualTo("{\"name\":\"Ada\"}"),
                () -> assertThat(operation.fields()).doesNotContainKey("Content-Length"));
    }
}
