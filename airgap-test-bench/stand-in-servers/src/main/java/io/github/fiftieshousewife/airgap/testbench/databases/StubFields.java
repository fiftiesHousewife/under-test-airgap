package io.github.fiftieshousewife.airgap.testbench.databases;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

// A procedure stub's fields as read from its JSON and written for the agent: a list or a text it must have, a value as
// text, and a field URL-encoded.
final class StubFields {

    private StubFields() {
    }

    static List<?> list(final Map<?, ?> object, final String name) {
        final Object value = object.get(name);
        if (!(value instanceof List)) {
            throw new IllegalArgumentException(name + " should be a list");
        }
        return (List<?>) value;
    }

    static String required(final Map<?, ?> object, final String name) {
        final String value = Values.text(object, name, null);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("it has no " + name);
        }
        return value;
    }

    // A value as written: a number without a decimal point if it has no fraction; null for a null
    static String text(final Object value) {
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return value == null ? null : value.toString();
    }

    static String encoded(final String field) {
        try {
            return URLEncoder.encode(field, "UTF-8");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException(never);
        }
    }
}
