package io.github.fiftieshousewife.airgap.testbench.servers;

import io.github.fiftieshousewife.airgap.agentapi.text.Secrets;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Builder;

// One request a stand-in server was sent, and its answer: the system, the request's method, path, query, content type
// and body, the answer's status, content type and body, and where the answer came from: recorded, built from the type
// the application reads it into, or the default empty object.
@Builder
final class Exchange {

    private final String system;
    private final String method;
    private final String path;
    private final String query;
    private final String requestContentType;
    private final String requestBody;
    private final RecordedResponses.Answer answer;
    private final String answeredBy;

    Map<String, Object> fields() {
        final Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("system", system);
        fields.put("method", method);
        fields.put("path", path);
        putIfAny(fields, "query", Secrets.removedFrom(query));
        putIfAny(fields, "request_content_type", requestContentType);
        putIfAny(fields, "request_body", requestBody == null ? null : Exchanges.cut(Secrets.removedFrom(requestBody)));
        fields.put("status", answer.getStatus());
        fields.put("content_type", answer.getContentType());
        fields.put("body", Exchanges.cut(answer.getBody()));
        fields.put("answered_by", answeredBy);
        return fields;
    }

    private static void putIfAny(final Map<String, Object> fields, final String name, final String value) {
        if (value != null && !value.isEmpty()) {
            fields.put(name, value);
        }
    }
}
