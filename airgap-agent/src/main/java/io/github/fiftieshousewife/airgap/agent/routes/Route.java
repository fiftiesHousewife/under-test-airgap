package io.github.fiftieshousewife.airgap.agent.routes;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;

/**
 * One route an application registered, as its framework keeps it: the HTTP method ({@code *} for any), the path, with
 * any variables as the framework writes them ({@code /owners/{id}}), the fields the handler reads, the request
 * parameters that choose it among others on the same path, the Java method that handles it, and whether it reads a
 * JSON body, with that body's properties.
 */
@Builder
@Getter(AccessLevel.PACKAGE)
public final class Route {

    private final String framework;
    private final String method;
    private final String path;
    @Singular
    private final List<String> fields;
    @Singular
    private final List<String> selectors;
    private final String handler;
    private final boolean jsonBody;
    @Singular
    private final List<String> bodyFields;

    /** @return the route as one JSON line of {@code <report>-routes.jsonl} */
    public String line() {
        return new Json().field("framework", framework).field("method", method).field("path", path)
                .array("fields", fields).array("selectors", selectors).field("handler", handler)
                .flag("json_body", jsonBody).array("body_fields", bodyFields).toString();
    }
}
