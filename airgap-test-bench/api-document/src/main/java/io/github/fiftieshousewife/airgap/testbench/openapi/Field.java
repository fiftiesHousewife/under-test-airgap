package io.github.fiftieshousewife.airgap.testbench.openapi;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Getter;

// One value an operation takes: a parameter in its path, query or headers, or a property of its body, by its name,
// with its schema's type and the value the document gives, if any. A required one is sent every time; any other only
// in its own turn. The values its schema's enum or its operation's prose allow are kept too, and the limits its
// schema puts on its value, such as a maximum or a pattern.
@Builder(toBuilder = true)
@Getter
final class Field {

    enum Place { PATH, QUERY, HEADER, BODY }

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,18}");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d{1,18}\\.\\d{1,18}");
    private static final Pattern TRUTH = Pattern.compile("true|false");
    private static final List<String> FREE_TEXT = Arrays.asList("string", "email", "");

    private final String name;
    private final Place place;
    private final String type;
    private final boolean required;
    private final String given;
    @Builder.Default private final List<String> allowed = Collections.emptyList();
    @Builder.Default private final Map<String, String> limits = Collections.emptyMap();

    // A body filled with values, as it is sent: a one-string body of free text as the text, as a Java String
    // parameter reads it; any other, a date, a UUID or one of a fixed set among them, as JSON, which the server parses
    static String bodyText(final Object filled, final Object body) {
        return filled instanceof String && body instanceof Field && ((Field) body).isFreeText() ? (String) filled
                : JsonWriting.of(filled);
    }

    private boolean isFreeText() {
        return allowed.isEmpty() && FREE_TEXT.contains(type);
    }

    // The value as its type is written in JSON: a number or true or false when it reads as one, else text, so a value
    // chosen to be wrong is still sent
    Object typed(final String value) {
        if ("boolean".equals(type)) {
            return TRUTH.matcher(value).matches() ? (Object) Boolean.valueOf(value) : value;
        }
        if (!"integer".equals(type) && !"number".equals(type)) {
            return value;
        }
        return number(value);
    }

    private static Object number(final String value) {
        if (WHOLE.matcher(value).matches()) {
            return Long.valueOf(value);
        }
        return DECIMAL.matcher(value).matches() ? (Object) Double.valueOf(value) : value;
    }
}
