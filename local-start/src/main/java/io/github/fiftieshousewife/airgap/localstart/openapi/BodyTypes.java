package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.List;
import java.util.Map;

// The name of the schema an operation's body refers to, the last part of its reference, as springdoc and swagger-core
// name a schema after the simple name of the class it was made from: Swagger 2's body parameter's, else the schema of
// the first content of OpenAPI 3's requestBody that refers to one. Empty if the body's schema is written in place.
final class BodyTypes {

    private BodyTypes() {
    }

    static String of(final List<Map<?, ?>> declared, final Map<?, ?> operation) {
        final String named = declared.stream().filter(each -> "body".equals(Nodes.text(each, "in")))
                .map(each -> Nodes.text(Nodes.map(each, "schema"), "$ref")).findFirst()
                .orElseGet(() -> inContent(Nodes.map(operation, "requestBody")));
        return named.substring(named.lastIndexOf('/') + 1);
    }

    private static String inContent(final Map<?, ?> requestBody) {
        return Nodes.map(requestBody, "content").values().stream()
                .map(each -> Nodes.text(Nodes.map(each, "schema"), "$ref")).filter(ref -> !ref.isEmpty())
                .findFirst().orElse("");
    }
}
