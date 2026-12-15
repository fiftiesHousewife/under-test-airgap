package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A nested property is a field of its own, named by its path from the body, so it doesn't take the value of a
// property of the same name elsewhere, as an object of booleans named for the fields they let a user override does;
// a property with only an example is sent in its own turn, with the example first; and one an optional object or
// array requires is optional too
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

    @Test
    void sendsAPropertyTheObjectRequiresEveryTimeAndOneWithOnlyAnExampleInItsOwnTurn() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"required\":"
                + " [\"officeId\"], \"properties\": {\"officeId\": {\"type\": \"integer\"}, \"clientTypeId\":"
                + " {\"type\": \"integer\", \"example\": 1}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.isOptional("officeId")).isFalse(),
                () -> assertThat(operation.isOptional("clientTypeId")).isTrue(),
                () -> assertThat(operation.fields()).containsEntry("clientTypeId", "1"));
    }

    @Test
    void sendsARequiredArrayOfValuesEveryTimeWithTheArraysExample() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/addresses\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"required\":"
                + " [\"usages\"], \"properties\": {\"usages\": {\"type\": \"array\", \"example\": \"HOME\","
                + " \"items\": {\"type\": \"string\"}}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.isOptional("usages")).isFalse(),
                () -> assertThat(operation.sent(operation.fields()).getBody()).isEqualTo("{\"usages\":[\"HOME\"]}"));
    }

    @Test
    void sendsAPropertyAnOptionalArrayRequiresOnlyInItsOwnTurn() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/groups\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"required\":"
                + " [\"name\", \"owner\"], \"properties\": {\"name\": {\"type\": \"string\"}, \"datatables\":"
                + " {\"type\": \"array\", \"items\": {\"type\": \"object\", \"required\": [\"registeredTableName\"],"
                + " \"properties\": {\"registeredTableName\": {\"type\": \"string\"}}}}, \"owner\": {\"type\":"
                + " \"object\", \"required\": [\"id\"], \"properties\": {\"id\": {\"type\": \"integer\"}}}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertAll(
                () -> assertThat(operation.isOptional("datatables.registeredTableName")).isTrue(),
                () -> assertThat(operation.isOptional("owner.id")).isFalse(),
                () -> assertThat(operation.isOptional("name")).isFalse());
    }

    // An array's item is no deeper than the array, so an array of objects that each hold an array of objects keeps
    // the innermost fields, as a product's payment allocations, each with its order of rules, need
    @Test
    void keepsTheFieldsOfAnArrayOfObjectsInsideAnArrayOfObjects() throws IOException {
        final String document = "{\"openapi\": \"3.0.3\", \"paths\": {\"/products\": {\"post\": {\"requestBody\":"
                + " {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\", \"properties\": {"
                + "\"allocation\": {\"type\": \"array\", \"items\": {\"type\": \"object\", \"properties\": {"
                + "\"orders\": {\"type\": \"array\", \"items\": {\"type\": \"object\", \"properties\": {"
                + "\"rule\": {\"type\": \"string\", \"example\": \"PENALTY\"}}}}}}}}}}}}}}}}";
        final Operation operation = ApiDocument.operations(document, Urls.of("http://localhost:8080/")).get(0);
        assertThat(operation.sent(operation.fields()).getBody())
                .isEqualTo("{\"allocation\":[{\"orders\":[{\"rule\":\"PENALTY\"}]}]}");
    }
}
