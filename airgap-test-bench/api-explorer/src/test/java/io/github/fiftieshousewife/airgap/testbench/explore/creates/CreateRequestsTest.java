package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// A create whose document gives its body as a single string sends a JSON object once the application shows it reads
// one, and a 400 that holds the name of a field it wasn't sent marks that field missing, though the document gives
// no such field
class CreateRequestsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/categories\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"string\"}}}}}}}}";
    private static final String NOT_AN_OBJECT = "{\"developerMessage\": \"The JSON syntax provided in the body of the"
            + " request is invalid: Expected BEGIN_OBJECT but was STRING\"}";
    private static final String MISSING = "{\"errors\": [{\"parameterName\": \"categoryname\","
            + " \"defaultUserMessage\": \"The parameter `categoryname` is mandatory.\"}]}";

    @Test
    void sendsAnObjectAfterTheApplicationRejectsAStringAndMarksMissingTheFieldsA400Holds() throws IOException {
        final CreateRequests requests = new CreateRequests(ApiDocument.operations(DOCUMENT,
                Urls.of("http://localhost:8080/")).get(0));
        final Map<String, String> first = requests.after(400, NOT_AN_OBJECT, Collections.singletonMap("body", "ag1"));
        final Map<String, String> second = requests.after(400, MISSING, Collections.emptyMap());

        assertAll(
                () -> assertThat(first).isEmpty(),
                () -> assertThat(second).containsExactly(entry("categoryname", "string")),
                () -> assertThat(requests.request(Collections.singletonMap("categoryname", "ag2")).getBody())
                        .isEqualTo("{\"categoryname\":\"ag2\"}"));
    }

    @Test
    void marksMissingTheNestedFieldWhoseLastPartA400Holds() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/rates\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\":"
                + " {\"name\": {\"type\": \"string\"}, \"periods\": {\"type\": \"array\", \"items\":"
                + " {\"type\": \"object\", \"properties\": {\"fromDate\": {\"type\": \"string\"}, \"rate\":"
                + " {\"type\": \"number\"}}}}}}}}}}}}}";
        final CreateRequests requests = new CreateRequests(ApiDocument.operations(document,
                Urls.of("http://localhost:8080/")).get(0));
        final String missing = "{\"errors\": [{\"parameterName\": \"fromDate\", \"defaultUserMessage\":"
                + " \"The parameter 'fromDate' is mandatory\"}, {\"parameterName\": \"rate\"}]}";

        assertThat(requests.after(400, missing, Collections.singletonMap("name", "ag1")))
                .containsExactly(entry("periods.fromDate", "string"), entry("periods.rate", "number"));
    }

    // The error names the field sent; the parameter it must be passed with is named only in its message
    @Test
    void marksMissingTheParameterA400SaysMustBePassedWithAFieldSent() throws IOException {
        final CreateRequests requests = new CreateRequests(ApiDocument.operations(DOCUMENT,
                Urls.of("http://localhost:8080/")).get(0));
        requests.after(400, NOT_AN_OBJECT, Collections.singletonMap("body", "ag1"));
        final String withFormat = "{\"errors\": [{\"parameterName\": \"transactionDate\", \"developerMessage\":"
                + " \"The parameter `transactionDate` requires a `dateFormat` parameter to be passed with it.\"}]}";

        assertThat(requests.after(400, withFormat, Collections.singletonMap("transactionDate", "ag2")))
                .containsExactly(entry("dateFormat", "string"));
    }

    @Test
    @DisplayName("A parameter a nested field must be passed with is sent beside it, not at the top")
    void marksMissingTheParameterBesideTheNestedFieldThatNeedsIt() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/products\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\":"
                + " {\"dateFormat\": {\"type\": \"string\"}, \"charts\": {\"type\": \"array\", \"items\":"
                + " {\"type\": \"object\", \"properties\": {\"fromDate\": {\"type\": \"string\"}}}}}}}}}}}}}";
        final CreateRequests requests = new CreateRequests(ApiDocument.operations(document,
                Urls.of("http://localhost:8080/")).get(0));
        final String withFormat = "{\"errors\": [{\"parameterName\": \"fromDate\", \"developerMessage\":"
                + " \"The parameter `fromDate` requires a `dateFormat` parameter to be passed with it.\"}]}";

        assertThat(requests.after(400, withFormat, Map.of("dateFormat", "dd MMMM yyyy", "charts.fromDate", "ag2")))
                .containsExactly(entry("charts.dateFormat", "string"));
    }
}
