package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// An operation whose document gives its body as a single value, such as a string, or gives it none, sends a JSON
// object once a response shows the application reads one: the object holds each value given a field the document
// doesn't place in the path, query or headers. An operation the document gives an object keeps its body
class OpenBodyTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {"
            + "\"/categories/{id}\": {\"put\": {\"parameters\": [{\"name\": \"id\", \"in\": \"path\", \"required\":"
            + " true, \"schema\": {\"type\": \"integer\"}}], \"requestBody\": {\"content\": {\"application/json\":"
            + " {\"schema\": {\"type\": \"string\"}}}}}},"
            + "\"/clients\": {\"post\": {\"requestBody\": {\"content\": {\"application/json\": {\"schema\":"
            + " {\"type\": \"object\", \"properties\": {\"name\": {\"type\": \"string\"}}}}}}}},"
            + "\"/jobs/run\": {\"post\": {}}}}";

    @Test
    void sendsAnObjectOfTheValuesGivenInPlaceOfAStringAfterA400OrA500() throws IOException {
        final Operation categories = operations().get(0);
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("id", "7");
        values.put("body", "text");
        values.put("categoryName", "Standard");
        final Sent sent = categories.withAnOpenJsonBody().sent(values);
        assertAll(
                () -> assertThat(categories.opensAfter(400)).isTrue(),
                () -> assertThat(categories.opensAfter(500)).isTrue(),
                () -> assertThat(categories.opensAfter(404)).isFalse(),
                () -> assertThat(categories.opensAfter(415)).isFalse(),
                () -> assertThat(categories.sent(values).getBody()).isEqualTo("text"),
                () -> assertThat(sent.getBody()).isEqualTo("{\"categoryName\":\"Standard\"}"),
                () -> assertThat(sent.getUrl().getPath()).isEqualTo("/categories/7"),
                () -> assertThat(sent.getContentType()).isEqualTo("application/json"));
    }

    @Test
    void leavesAPathIntoTheBodyToTheExplorerThatWritesItAsAListOrAnObject() throws IOException {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("id", "7");
        values.put("loans[0]", "12");
        values.put("terms.rate", "5");
        values.put("locale", "en");
        assertThat(operations().get(0).withAnOpenJsonBody().sent(values).getBody()).isEqualTo("{\"locale\":\"en\"}");
    }

    @Test
    void sendsTheValuesGivenAsAnObjectToAWriteTheDocumentGivesNoBody() throws IOException {
        final Operation run = operations().get(2);
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("jobName", "nightly");
        assertAll(
                () -> assertThat(run.sent(new LinkedHashMap<>()).getBody()).isEqualTo("{}"),
                () -> assertThat(run.sent(values).getBody()).isEqualTo("{\"jobName\":\"nightly\"}"));
    }

    @Test
    void keepsABodyTheDocumentGivesAsAnObject() throws IOException {
        final Operation clients = operations().get(1);
        assertAll(
                () -> assertThat(clients.opensAfter(500)).isFalse(),
                () -> assertThat(clients.opensAfter(400)).isFalse(),
                () -> assertThat(clients.withAnOpenJsonBody()).isSameAs(clients));
    }

    private static List<Operation> operations() throws IOException {
        return ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/"));
    }
}
