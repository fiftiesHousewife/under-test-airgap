package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.net.URL;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;

/**
 * One request made from an operation and the values given its fields: its method, its address with the path's values
 * and the query in it, its headers, and its body, as JSON or a form, or empty with no content type if it has none.
 */
@Builder(toBuilder = true)
@Getter
public final class Sent {
    private final String method;
    private final URL url;
    private final Map<String, String> headers;
    private final String body;
    private final String contentType;
}
