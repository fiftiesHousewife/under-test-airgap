package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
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

    // Each field, holding its own name as its value
    private static Map<String, String> sent(final String... names) {
        final Map<String, String> sent = new LinkedHashMap<>();
        Arrays.stream(names).forEach(name -> sent.put(name, "value of " + name));
        return sent;
    }

    @Test
    void readsANameThatIsAValueSentAsTheFieldThatHeldItAndSendsNoFieldOfThatName() throws IOException {
        final String response = "{\"errors\": [{\"developerMessage\": \"The parameter `locale` has an invalid language"
                + " value agi8km .\", \"defaultUserMessage\": \"locale\", \"parameterName\": \"agi8km\"}]}";
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("name", "sms");
        sent.put("locale", "agi8km");
        assertAll(
                () -> assertThat(Rejections.withValuesNotValid(response, sent)).containsExactly("locale"),
                () -> assertThat(Rejections.toSend(operation(), response, sent)).isEmpty());
    }

    @Test
    void sendsEachFieldTheResponseNamesThatTheRequestDidntHold() throws IOException {
        final Operation operation = operation();
        assertAll(
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\": \"locale\"},"
                        + " {\"field\": \"dateFormat\"}, {\"parameterName\": \"\"}, {\"parameterName\":"
                        + " \"officeId\"}, {\"parameterName\": \"fullname\"}], \"field\": 7}",
                        sent("fullname"))).containsExactly("locale", "dateFormat"),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\":"
                        + " \"createClient.request.legalFormId\"}]}", sent()))
                        .containsExactly("legalFormId"),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\":"
                        + " \"accountToCredit, creditTags\"}]}", sent()))
                        .containsExactly("accountToCredit", "creditTags"),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"parameterName\": \"command\","
                        + " \"developerMessage\": \"The query parameter command has an unsupported value of: null\","
                        + " \"userMessageGlobalisationCode\": \"error.msg.query.parameter.value.unsupported\"}]}",
                        sent())).containsExactly("command"),
                () -> assertThat(Rejections.toSend(operation, "Bad Request", sent())).isEmpty());
    }

    @Test
    void sendsAloneEachSentFieldTheResponseSaysItDoesntTake() {
        final String response = "{\"errors\": [{\"parameterName\": \"fullname\", \"developerMessage\": \"The"
                + " parameter `fullname` cannot also be provided when `firstname` is populated\"},"
                + " {\"parameterName\": \"legacyFee\", \"developerMessage\": \"The parameter legacyFee is not"
                + " supported\"}, {\"parameterName\": \"locale\", \"developerMessage\": \"is mandatory\"},"
                + " {\"parameterName\": \"other\", \"defaultUserMessage\": \"not supported\"}]}";
        assertThat(Rejections.toSendAlone(response, sent("fullname", "firstname", "legacyFee", "locale")))
                .containsExactly("fullname", "legacyFee");
    }

    // A field allowed only beside another value, as a message key says it (supported.only.for) and as RFC 7807's
    // invalid-params give a reason (https://www.rfc-editor.org/rfc/rfc7807#section-3)
    @Test
    void sendsAloneAFieldTheResponseSaysIsTakenOnlyWithAnotherValue() {
        final String messageKey = "{\"errors\": [{\"parameterName\": \"firstDayOfMonth\","
                + " \"userMessageGlobalisationCode\":"
                + " \"validation.msg.product.firstDayOfMonth.supported.only.for.semi.monthly.frequency\"}]}";
        final String problem = "{\"type\": \"https://example.com/validation\", \"title\": \"Bad Request\","
                + " \"invalid-params\": [{\"name\": \"discountCode\", \"reason\": \"only allowed when customerType is"
                + " BUSINESS\"}]}";
        assertAll(
                () -> assertThat(Rejections.toSendAlone(messageKey, sent("firstDayOfMonth", "name")))
                        .containsExactly("firstDayOfMonth"),
                () -> assertThat(Rejections.toSendAlone(problem, sent("discountCode", "name")))
                        .containsExactly("discountCode"));
    }

    @Test
    void namesEachSentFieldWhoseValueTheResponseSaysIsntValid() {
        final String response = "{\"developerMessage\": \"The request was invalid.\", \"errors\":"
                + " [{\"parameterName\": \"repaymentEvery\", \"developerMessage\": \"The parameter"
                + " `repaymentEvery` has value: true which is invalid integer value\"},"
                + " {\"parameterName\": \"locale\", \"developerMessage\": \"is mandatory\"},"
                + " {\"parameterName\": \"command\", \"developerMessage\": \"The query parameter command has an"
                + " unsupported value of: airgap\"}]}";
        final Map<String, String> sent = sent("repaymentEvery", "locale", "command");
        assertAll(
                () -> assertThat(Rejections.withValuesNotValid(response, sent))
                        .containsExactly("repaymentEvery", "command"),
                () -> assertThat(Rejections.toSendAlone(response, sent)).isEmpty());
    }

    // An error naming a field and echoing the value sent rejects that value, whatever its words, as Spring's
    // rejectedValue and an application's arguments do; one naming a field without the value doesn't
    @Test
    void namesASentFieldWhoseValueAnErrorAboutItEchoes() {
        final String response = "{\"errors\": [{\"parameterName\": \"period\", \"developerMessage\": \"Failed data"
                + " validation due to: parameter.value.error.\", \"args\": [{\"value\": 7544027}]},"
                + " {\"field\": \"name\", \"rejectedValue\": \"ag5mk3\", \"message\": \"size must be 1\"},"
                + " {\"parameterName\": \"tenure\", \"developerMessage\": \"is mandatory\", \"args\": [{}]}]}";
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("period", "7544027");
        sent.put("name", "ag5mk3");
        sent.put("tenure", "12");
        assertThat(Rejections.withValuesNotValid(response, sent)).containsExactly("period", "name");
    }

    // An application may list every field it dropped, sent or not, and none of them is missing
    @Test
    void sendsNoFieldTheResponseSaysItDoesntTakeAsMissing() throws IOException {
        final String response = "{\"errors\": [{\"field\": \"legalFormId\", \"message\": \"The parameter"
                + " legalFormId is not supported.\"}, {\"field\": \"nickname\", \"message\": \"Unrecognized"
                + " field nickname\"}, {\"field\": \"firstname\", \"message\": \"must not be blank\"}]}";
        assertThat(Rejections.toSend(operation(), response, sent())).containsExactly("firstname");
    }

    @Test
    void readsAValueAlreadyUsedAsNotValidForTheFieldItsTypeNames() {
        final String response = "{\"type\": \"https://example.org/problem/login-already-used\", \"title\":"
                + " \"Bad Request\", \"status\": 400, \"message\": \"error.userexists\","
                + " \"params\": \"userManagement\"}";
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("login", "admin");
        sent.put("email", "admin@localhost");
        assertThat(Rejections.withValuesNotValid(response, sent)).containsExactly("login");
    }
}
