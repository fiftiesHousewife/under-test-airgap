package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

// After an operation is responded to with 400, it sends every time each field the response names under a key such as
// parameterName, at any depth, even one the document doesn't give, unless the request held it; its path's values are
// always sent, so they aren't added, and a response that isn't JSON names nothing
class RejectionsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/offices/{officeId}/clients\":"
            + " {\"post\": {\"parameters\": [{\"name\": \"officeId\", \"in\": \"path\", \"required\": true}],"
            + " \"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"required\": [\"firstname\"], \"properties\": {\"firstname\": {\"type\": \"string\"},"
            + " \"legalFormId\": {\"type\": \"integer\"}}}}}}}}}}";

    private static Operation operation() throws IOException {
        return ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0);
    }

    @Test
    void sendsEachFieldTheResponseNamesThatTheRequestDidntHold() throws IOException {
        final Operation operation = operation();
        assertAll(
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\": \"locale\"},"
                        + " {\"field\": \"dateFormat\"}, {\"parameterName\": \"\"}, {\"parameterName\":"
                        + " \"officeId\"}, {\"parameterName\": \"fullname\"}], \"field\": 7}",
                        Collections.singleton("fullname"))).containsExactly("locale", "dateFormat"),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\":"
                        + " \"createClient.request.legalFormId\"}]}", Collections.emptySet()))
                        .containsExactly("legalFormId"),
                () -> assertThat(Rejections.toSend(operation, "Bad Request", Collections.emptySet())).isEmpty());
    }

    @Test
    void sendsAloneEachSentFieldTheResponseSaysItDoesntTake() {
        final String response = "{\"errors\": [{\"parameterName\": \"fullname\", \"developerMessage\": \"The"
                + " parameter `fullname` cannot also be provided when `firstname` is populated\"},"
                + " {\"parameterName\": \"legacyFee\", \"developerMessage\": \"The parameter legacyFee is not"
                + " supported\"}, {\"parameterName\": \"locale\", \"developerMessage\": \"is mandatory\"},"
                + " {\"parameterName\": \"other\", \"defaultUserMessage\": \"not supported\"}]}";
        assertThat(Rejections.toSendAlone(response, new HashSet<>(Arrays.asList("fullname", "firstname",
                "legacyFee", "locale")))).containsExactly("fullname", "legacyFee");
    }

    @Test
    void namesEachSentFieldWhoseValueTheResponseSaysIsntValid() {
        final String response = "{\"developerMessage\": \"The request was invalid.\", \"errors\":"
                + " [{\"parameterName\": \"repaymentEvery\", \"developerMessage\": \"The parameter"
                + " `repaymentEvery` has value: true which is invalid integer value\"},"
                + " {\"parameterName\": \"locale\", \"developerMessage\": \"is mandatory\"},"
                + " {\"parameterName\": \"command\", \"developerMessage\": \"The query parameter command has an"
                + " unsupported value of: airgap\"}]}";
        final Set<String> sent = new HashSet<>(Arrays.asList("repaymentEvery", "locale", "command"));
        assertAll(
                () -> assertThat(Rejections.withValuesNotValid(response, sent))
                        .containsExactly("repaymentEvery", "command"),
                () -> assertThat(Rejections.toSendAlone(response, sent)).isEmpty());
    }
}
