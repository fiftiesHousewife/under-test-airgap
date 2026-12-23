package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreateDocumentTest {

    private static final String DOCUMENT = "{\"openapi\":\"3.0.1\",\"paths\":{"
            + "\"/v1/loans\":{\"post\":{\"requestBody\":{\"content\":{\"application/json\":{\"schema\":"
            + "{\"properties\":{\"principal\":{\"type\":\"number\",\"example\":100},"
            + "\"note\":{\"type\":\"string\",\"example\":\"first\"}}}}}}}},"
            + "\"/v1/loans/{loanId}/notes\":{\"post\":{\"parameters\":[{\"name\":\"loanId\",\"in\":\"path\","
            + "\"required\":true,\"schema\":{\"type\":\"integer\"}}],"
            + "\"requestBody\":{\"content\":{\"application/json\":"
            + "{\"schema\":{\"properties\":{\"text\":{\"type\":\"string\"}}}}}}}}}}";

    @Test
    @DisplayName("The create's body is its example with each value given, a null leaving the field out")
    void givesTheExampleWithTheValuesGiven() throws IOException {
        final Map<String, Object> given = new LinkedHashMap<>();
        given.put("note", null);
        given.put("productId", 1L);
        assertThat(CreateDocument.of(DOCUMENT, Urls.of("http://localhost:8080/app"), "POST /loans").example(given))
                .containsExactly(entry("principal", 100L), entry("productId", 1L));
    }

    @Test
    @DisplayName("A value given for the path goes in the path, not the body")
    void putsAPathValueInThePath() throws IOException {
        final CreateDocument notes = CreateDocument.of(DOCUMENT, Urls.of("http://localhost:8080/app"), "POST /notes");
        final Map<String, Object> given = new LinkedHashMap<>();
        given.put("loanId", 7L);
        given.put("text", "due");
        assertThat(notes.pathValues(given)).containsExactly(entry("loanId", "7"));
    }

    @Test
    @DisplayName("A value given is read as JSON, each by its field")
    void readsEachValueGivenAsJson() {
        assertThat(GraphCreate.given(Arrays.asList("productId=1", "note=null", "type=\"term\"")))
                .containsEntry("productId", 1L)
                .containsEntry("note", null)
                .containsEntry("type", "term");
    }
}
