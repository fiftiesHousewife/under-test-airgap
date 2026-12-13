package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The name of the schema an operation's body refers to, which springdoc and swagger-core take from its class
class BodyTypesTest {

    private static Map<String, Object> node(final Object... keysAndValues) {
        final Map<String, Object> node = new LinkedHashMap<>();
        for (int at = 0; at < keysAndValues.length; at += 2) {
            node.put((String) keysAndValues[at], keysAndValues[at + 1]);
        }
        return node;
    }

    private static Map<String, Object> refersTo(final String reference) {
        return node("schema", node("$ref", reference));
    }

    @Test
    void readsTheSchemaNameOfASwagger2BodyAnOpenApi3BodyAndNoneForASchemaInPlace() {
        final List<Map<?, ?>> swagger2 = Collections.singletonList(node("in", "body", "schema",
                node("$ref", "#/definitions/PostLoansRequest")));
        final Map<String, Object> openApi3 = node("requestBody", node("content", node("text/plain",
                node("schema", node("type", "string")), "application/json",
                refersTo("#/components/schemas/PostClientsRequest"))));
        final Map<String, Object> inPlace = node("requestBody", node("content", node("application/json",
                node("schema", node("type", "object")))));

        assertThat(Arrays.asList(BodyTypes.of(swagger2, Collections.emptyMap()),
                BodyTypes.of(Collections.emptyList(), openApi3), BodyTypes.of(Collections.emptyList(), inPlace)))
                .containsExactly("PostLoansRequest", "PostClientsRequest", "");
    }
}
