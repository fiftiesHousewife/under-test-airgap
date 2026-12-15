package io.github.fiftieshousewife.airgap.testbench.behaviourtests.code;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A behaviour's body as JSON, where a number the test gives at run time stands unquoted as {given.officeId}: each such
// token is quoted with a marker to parse, and unquoted again once the body is written
public final class TemplateBody {

    private static final Pattern UNQUOTED = Pattern.compile("(?<![\"\\w])(\\{(?:given\\.[^}\"]+|today(?:[+-]\\d+)?)})");
    private static final Pattern MARKED = Pattern.compile("\"airgap-unquoted:(\\{[^\"]+})\"");

    private TemplateBody() {
    }

    static Object parsed(final String body) {
        return JsonText.parse(UNQUOTED.matcher(body).replaceAll("\"airgap-unquoted:$1\""));
    }

    public static String written(final Object body) {
        final Matcher marked = MARKED.matcher(JsonWriting.of(body));
        final StringBuffer written = new StringBuffer();
        while (marked.find()) {
            marked.appendReplacement(written, Matcher.quoteReplacement(marked.group(1)));
        }
        return marked.appendTail(written).toString();
    }

    // The body of a behaviour's request, if it is a JSON object; none for text, a form or no body
    public static Optional<Map<?, ?>> objectIn(final Map<?, ?> behaviour) {
        final Map<?, ?> request = Values.map(behaviour, "request");
        final String body = String.valueOf(request.containsKey("body") ? request.get("body") : "null").trim();
        try {
            final Object read = parsed(body);
            return read instanceof Map ? Optional.of((Map<?, ?>) read) : Optional.empty();
        } catch (IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }
}
