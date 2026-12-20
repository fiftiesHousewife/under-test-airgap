package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Examples;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Json;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class BodyEditsTest {

    private static final String BODY = "{\"name\":\"x\",\"address\":{\"city\":\"Leeds\"},\"lines\":[{\"amount\":5}]}";

    @Test
    @DisplayName("A field is found by its path, through objects and the first item of each list")
    void findsAFieldByItsPath() {
        final Solve s = Sessions.on(BODY);
        assertAll(
                () -> assertThat(s.bodyEdits.lookup("address.city", false)).isEqualTo("Leeds"),
                () -> assertThat(s.bodyEdits.lookup("lines[].amount", false)).isEqualTo(5L),
                () -> assertThat(s.bodyEdits.lookup("lines.amount", false)).isEqualTo(5L),
                () -> assertThat(s.bodyEdits.lookup("address.street", false)).isNull(),
                () -> assertThat(s.bodyEdits.lookup("name", true)).isEqualTo(Boolean.TRUE),
                () -> assertThat(s.bodyEdits.has("address.street")).isFalse());
    }

    @Test
    @DisplayName("A field set or left out changes a copy of the body, making the objects and lists on its path")
    void editsACopyOfTheBody() {
        final Solve s = Sessions.on(BODY);
        assertAll(
                () -> assertThat(Json.write(s.bodyEdits.with("address.city", "York", false)))
                        .isEqualTo("{\"name\":\"x\",\"address\":{\"city\":\"York\"},\"lines\":[{\"amount\":5}]}"),
                () -> assertThat(Json.write(s.bodyEdits.with("lines[].amount", 7L, false)))
                        .isEqualTo("{\"name\":\"x\",\"address\":{\"city\":\"Leeds\"},\"lines\":[{\"amount\":7}]}"),
                () -> assertThat(Json.write(s.bodyEdits.with("name", null, true)))
                        .isEqualTo("{\"address\":{\"city\":\"Leeds\"},\"lines\":[{\"amount\":5}]}"),
                () -> assertThat(Json.write(s.bodyEdits.with("tags[]", "a", false))).endsWith(",\"tags\":[\"a\"]}"),
                () -> assertThat(Json.write(s.bodyEdits.with("client.office.id", 1L, false)))
                        .endsWith(",\"client\":{\"office\":{\"id\":1}}}"),
                () -> assertThat(Json.write(s.body)).isEqualTo(BODY));
    }

    @Test
    @DisplayName("A value may only be set where the example holds a value of the same kind, or none")
    void keepsTheExamplesKinds() {
        final Solve s = Sessions.on("{\"amount\":5,\"name\":\"x\"}");
        s.body = new HashMap<>();
        assertAll(
                () -> assertThat(s.bodyEdits.sameKind("amount", 3L)).isTrue(),
                () -> assertThat(s.bodyEdits.sameKind("amount", "3")).isFalse(),
                () -> assertThat(s.bodyEdits.sameKind("name", "y")).isTrue(),
                () -> assertThat(s.bodyEdits.sameKind("other", true)).isTrue(),
                () -> assertThat(s.body).isEmpty());
    }

    @Test
    @DisplayName("A date is sent in the body's own date format and locale, or as ISO text when it has none")
    void sendsDatesInTheBodysFormat() {
        assertAll(
                () -> assertThat(Sessions.on("{\"dateFormat\":\"dd MMMM yyyy\",\"locale\":\"en\"}")
                        .bodyEdits.asSent(LocalDate.of(2024, 1, 1))).isEqualTo("01 January 2024"),
                () -> assertThat(Sessions.on("{}").bodyEdits.asSent(LocalDate.of(2024, 1, 1))).isEqualTo("2024-01-01"));
    }

    @Test
    @DisplayName("The fields whose values differ between two bodies are those changed")
    void findsTheFieldsChanged() {
        final Map<String, Object> before = parsed("{\"a\":1,\"b\":2,\"d\":null}");
        final Map<String, Object> after = parsed("{\"a\":1,\"b\":3,\"c\":4}");
        assertThat(PathFields.changedFields(before, after)).containsExactlyInAnyOrder("b", "c", "d");
    }

    @Test
    @DisplayName("The API document's example for an endpoint's body is made from its schema")
    void makesTheExampleFromTheSchema() {
        final Object doc = Json.parse("{\"paths\":{\"/loans\":{\"post\":{\"requestBody\":{\"content\":"
                + "{\"application/json\":{\"schema\":{\"$ref\":\"#/components/schemas/Loan\"}}}}}}},"
                + "\"components\":{\"schemas\":{\"Loan\":{\"properties\":{"
                + "\"amount\":{\"type\":\"number\",\"example\":100},"
                + "\"lines\":{\"type\":\"array\",\"items\":{\"properties\":{\"id\":{\"example\":1}}}},"
                + "\"note\":{\"type\":\"string\"}}}}}}");
        assertThat(Json.write(Examples.example(doc, "/loans"))).isEqualTo("{\"amount\":100,\"lines\":[{\"id\":1}]}");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parsed(final String json) {
        return (Map<String, Object>) Json.parse(json);
    }
}
