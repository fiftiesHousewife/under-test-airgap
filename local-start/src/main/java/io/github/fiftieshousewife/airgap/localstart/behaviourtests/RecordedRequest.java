package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

// A behaviour's request as a test sends it: the one the explorer kept, or, from behaviours kept before it kept them,
// its values as the explorer's browser sends a page's form, posted, or as a GET's query; each given value as its token
// and each relative date as it is, which Given fills when the test runs.
final class RecordedRequest {

    static final String FORM = "application/x-www-form-urlencoded";
    private static final String TODAY = "{today";

    private RecordedRequest() {
    }

    // address, content_type, body and headers, each there
    static Map<String, Object> of(final Map<?, ?> behaviour) {
        final Map<?, ?> kept = Values.map(behaviour, "request");
        final Map<String, Object> request = kept.isEmpty() ? fromValues(behaviour)
                : request(Values.text(kept, "address", "/"), Values.text(kept, "content_type", ""),
                        Values.text(kept, "body", ""));
        request.put("headers", Values.textMap(kept, "headers"));
        return request;
    }

    private static Map<String, Object> fromValues(final Map<?, ?> behaviour) {
        final String form = formOf(behaviour);
        final String address = Values.text(behaviour, "address", "/");
        if ("POST".equals(Values.text(behaviour, "method", "GET"))) {
            return request(address, form.isEmpty() ? "" : FORM, form);
        }
        return request(form.isEmpty() ? address : address + "?" + form, "", "");
    }

    private static Map<String, Object> request(final String address, final String contentType, final String body) {
        final Map<String, Object> request = new LinkedHashMap<>();
        request.put("address", address);
        request.put("content_type", contentType);
        request.put("body", body);
        return request;
    }

    // The method the request is sent with: a form that isn't posted is sent as a GET's query
    static String methodOf(final Map<?, ?> behaviour) {
        final String method = Values.text(behaviour, "method", "GET");
        return Values.map(behaviour, "request").isEmpty() && !"POST".equals(method) ? "GET" : method;
    }

    private static String formOf(final Map<?, ?> behaviour) {
        final StringJoiner form = new StringJoiner("&");
        Values.textMap(behaviour, "values").forEach((name, value) -> form.add(encoded(name) + "="
                + (value.startsWith(TODAY) ? value : encoded(value))));
        Values.texts(behaviour, "given").forEach(name -> form.add(encoded(name) + "={given." + name + "}"));
        return form.toString();
    }

    private static String encoded(final String text) {
        try {
            return URLEncoder.encode(text, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException(never);
        }
    }
}
