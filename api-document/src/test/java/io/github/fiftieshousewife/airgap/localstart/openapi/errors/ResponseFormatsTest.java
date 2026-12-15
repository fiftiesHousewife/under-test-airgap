package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each rule that reads a response's wording, on the error formats frameworks document, so it holds beyond the
// application it was found on. Sources, each the shape and the messages used:
// Hibernate Validator's messages: ValidationMessages.properties in github.com/hibernate/hibernate-validator
// Spring Boot's errors entries: FieldError.java in github.com/spring-projects/spring-framework, DefaultErrorAttributes
// Quarkus: github.com/quarkusio/quarkus, docs/src/main/asciidoc/validation.adoc
// RESTEasy: github.com/resteasy/resteasy, resteasy-core-spi/.../api/validation/ResteasyConstraintViolation.java
// ASP.NET Core: learn.microsoft.com/en-us/aspnet/core/web-api/advanced/formatting, ValidationProblemDetails
// RFC 7807 section 3 (invalid-params) and RFC 9457 section 3 (errors with pointer): www.rfc-editor.org
// JSON:API error objects: jsonapi.org/examples/#error-objects
// Jackson's messages: github.com/FasterXML/jackson-databind, UnrecognizedPropertyException.java
// Hibernate ORM's entity not found: EntityManagerFactoryBuilderImpl.java (6.6), UnresolvableObjectException.java (7)
class ResponseFormatsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/orders\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"properties\": {\"name\": {\"type\": \"string\"}, \"title\": {\"type\": \"string\"},"
            + " \"age\": {\"type\": \"integer\"}, \"firstName\": {\"type\": \"string\"}, \"value\": {\"type\":"
            + " \"integer\"}, \"profile\": {\"type\": \"object\", \"properties\": {\"color\": {\"type\":"
            + " \"string\"}}}}}}}}}}}}";

    private static Map<String, String> sent(final String... namesAndValues) {
        final Map<String, String> sent = new LinkedHashMap<>();
        for (int at = 0; at < namesAndValues.length; at += 2) {
            sent.put(namesAndValues[at], namesAndValues[at + 1]);
        }
        return sent;
    }

    private static LinkedHashSet<String> values(final String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }

    @Test
    void readsTheFieldEachFormatNamesAsMissing() throws IOException {
        final Operation operation = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(Rejections.toSend(operation, "{\"status\": 400, \"errors\": [{\"field\": \"name\","
                        + " \"defaultMessage\": \"must not be blank\", \"code\": \"NotBlank\", \"objectName\":"
                        + " \"order\"}], \"path\": \"/orders\"}", sent())).containsExactly("name"),
                () -> assertThat(Rejections.toSend(operation, "{\"title\": \"Constraint Violation\", \"status\": 400,"
                        + " \"violations\": [{\"field\": \"create.order.title\", \"message\": \"must not be blank\"}]}",
                        sent())).containsExactly("title"),
                () -> assertThat(Rejections.toSend(operation, "{\"parameterViolations\": [{\"constraintType\":"
                        + " \"PARAMETER\", \"path\": \"create.arg0.name\", \"message\": \"must not be null\","
                        + " \"value\": \"\"}]}", sent())).containsExactly("name"));
    }

    @Test
    void readsTheFieldEachProblemFormatNamesAsMissing() throws IOException {
        final Operation operation = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(Rejections.toSend(operation, "{\"title\": \"One or more validation errors"
                        + " occurred.\", \"status\": 400, \"errors\": {\"Value\": [\"The Value field is"
                        + " required.\"]}}", sent())).containsExactly("value"),
                () -> assertThat(Rejections.toSend(operation, "{\"title\": \"Your request parameters didn't"
                        + " validate.\", \"invalid-params\": [{\"name\": \"age\", \"reason\": \"must be a positive"
                        + " integer\"}]}", sent())).containsExactly("age"),
                () -> assertThat(Rejections.toSend(operation, "{\"title\": \"Your request is not valid.\","
                        + " \"errors\": [{\"detail\": \"must be 'green', 'red' or 'blue'\", \"pointer\":"
                        + " \"#/profile/color\"}]}", sent())).containsExactly("profile.color"),
                () -> assertThat(Rejections.toSend(operation, "{\"errors\": [{\"status\": \"422\", \"source\":"
                        + " {\"pointer\": \"/data/attributes/firstName\"}, \"title\": \"Invalid Attribute\","
                        + " \"detail\": \"First name must contain at least two characters.\"}]}", sent()))
                        .containsExactly("firstName"));
    }

    @Test
    void readsTheValuesABoundOrARangeOffersAndNothingElseTheEntryHolds() {
        assertAll(
                () -> assertThat(OfferedValues.of("{\"errors\": [{\"codes\": [\"Min.order.quantity\","
                        + " \"Min.quantity\", \"Min.int\", \"Min\"], \"defaultMessage\": \"must be greater than or"
                        + " equal to 1\","
                        + " \"objectName\": \"order\", \"field\": \"quantity\", \"rejectedValue\": 0, \"code\":"
                        + " \"Min\"}]}", sent("quantity", "0"))).containsEntry("quantity", values("1")),
                () -> assertThat(OfferedValues.of("{\"violations\": [{\"field\": \"create.order.quantity\","
                        + " \"message\": \"must be less than or equal to 5\"}]}", sent("quantity", "9")))
                        .containsEntry("quantity", values("5")),
                () -> assertThat(OfferedValues.of("{\"errors\": {\"Value\": [\"The field Value must be between 1"
                        + " and 10.\"]}}", sent("Value", "0"))).containsEntry("Value", values("1", "10")),
                () -> assertThat(OfferedValues.of("{\"invalid-params\": [{\"name\": \"color\", \"reason\": \"must"
                        + " be 'green', 'red' or 'blue'\"}]}", sent("color", "x")))
                        .containsEntry("color", values("green", "red", "blue")));
    }

    @Test
    void readsAFieldWhoseValueIsntValidOrThatIsntTakenInEachFormat() {
        assertAll(
                () -> assertThat(Rejections.withValuesNotValid("{\"errors\": [{\"field\": \"email\","
                        + " \"defaultMessage\": \"must be a well-formed email address\", \"rejectedValue\": \"x\"}]}",
                        sent("email", "x"))).containsExactly("email"),
                () -> assertThat(Rejections.withValuesNotValid("{\"invalid-params\": [{\"name\": \"age\", \"reason\":"
                        + " \"must be a positive integer\"}]}", sent("age", "x"))).containsExactly("age"),
                () -> assertThat(Rejections.withValuesNotValid("{\"violations\": [{\"field\": \"create.order.code\","
                        + " \"message\": \"must match \\\"[A-Z]{3}\\\"\"}]}", sent("code", "x")))
                        .containsExactly("code"),
                () -> assertThat(Rejections.toSendAlone("{\"status\": 400, \"error\": \"Bad Request\", \"message\":"
                        + " \"JSON parse error: Unrecognized field \\\"legacyFee\\\" (class com.example.Order), not"
                        + " marked as ignorable (2 known properties: \\\"name\\\", \\\"quantity\\\"])\", \"path\":"
                        + " \"/orders\"}", sent("legacyFee", "1", "name", "Ann")))
                        .containsExactly("legacyFee"));
    }

    @Test
    void readsARowThatIsntThereAsHibernateOrmWordsIt() {
        assertAll(
                () -> assertThat(MissingRows.named("{\"message\": \"Unable to find com.example.Owner with id 42\"}",
                        sent("ownerId", "42", "petId", "42"))).containsExactly("ownerId"),
                () -> assertThat(MissingRows.named("{\"message\": \"No row with the given identifier exists for"
                        + " entity [com.example.Owner with id '42']\"}", sent("ownerId", "42")))
                        .containsExactly("ownerId"),
                () -> assertThat(MissingRows.named("{\"message\": \"No row with the given identifier exists:"
                        + " [com.example.Owner#42]\"}", sent("ownerId", "42"))).containsExactly("ownerId"),
                () -> assertThat(MissingRows.named("{\"message\": \"Unable to find com.example.Owner with id 42\"}",
                        Collections.emptyMap())).isEmpty());
    }

    @Test
    void mentionsAFieldAnErrorAboutAnotherPathNamesInWords() {
        assertThat(Mentions.of("{\"errors\": {\"DeliveryDate\": [\"The field Delivery Date must be a future"
                + " date.\"]}}", values("deliveryDate", "name"))).containsExactly("deliveryDate");
    }
}
