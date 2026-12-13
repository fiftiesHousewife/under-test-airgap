package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A parameter's value is the first its operation's prose writes as name=value, in an example request or in backticks,
// and never one written under a longer name that ends with it. Every value the prose or the schema's enum allows is
// kept, for the explorer to try after the first.
class ProseValuesTest {

    @Test
    void readsTheFirstValueTheProseWritesForTheName() {
        final String prose = "In case of command=`undo`: undoes it. Example Requests: centers/template?"
                + "subofficeId=7&officeId=2 or command='approve'";
        assertAll(
                () -> assertThat(ProseValues.of(prose, "command")).isEqualTo("undo"),
                () -> assertThat(ProseValues.of(prose, "officeId")).isEqualTo("2"),
                () -> assertThat(ProseValues.of(prose, "staffId")).isEmpty(),
                () -> assertThat(ProseValues.of(prose, "")).isEmpty());
    }

    @Test
    void keepsEveryValueTheProseOrTheEnumAllows() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/loans/{loanId}\": {\"post\": {"
                + "\"description\": \"Approve: command=approve. Reject: command=reject. Undo: command=approve\","
                + " \"parameters\": [{\"name\": \"command\", \"in\": \"query\"}, {\"name\": \"status\","
                + " \"in\": \"query\", \"schema\": {\"type\": \"string\", \"enum\": [\"OPEN\", \"CLOSED\"]}}]}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.allowedOf("command")).containsExactly("approve", "reject"),
                () -> assertThat(operation.allowedOf("status")).containsExactly("OPEN", "CLOSED"),
                () -> assertThat(operation.fields()).containsEntry("command", "approve")
                        .containsEntry("status", "OPEN"),
                () -> assertThat(operation.allowedOf("loanId")).isEmpty());
    }

    @Test
    void readsAValueAResponsesDescriptionWrites() {
        final Map<String, Object> operation = Map.of("summary", "Start or stop the scheduler", "responses", Map.of(
                "202", Map.of("description", "POST :  scheduler?command=start\n\nPOST : scheduler?command=stop")));

        assertThat(ProseValues.all(ProseValues.proseOf(operation), "command")).containsExactly("start", "stop");
    }
}
