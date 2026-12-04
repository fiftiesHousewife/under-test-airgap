package io.github.fiftieshousewife.airgap.localstart.playwright;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A behaviour's values as Java: query parameters for a GET, a form for a POST. A value the settings give is read
// from its system property; a date kept relative to today is made on the day the test runs.
final class Fields {

    private static final Pattern RELATIVE_DATE = Pattern.compile("\\{today([+-]\\d++)?+}");

    private Fields() {
    }

    static String of(final String method, final Map<?, ?> behaviour) {
        final StringBuilder fields = new StringBuilder();
        final boolean form = "POST".equals(method);
        final String setter = form ? ".set(" : ".setQueryParam(";
        Values.map(behaviour, "values").forEach((name, value) -> fields.append(setter)
                .append(JsonWriting.quoted(String.valueOf(name))).append(", ").append(valueOf(String.valueOf(value)))
                .append(')'));
        Values.texts(behaviour, "given").forEach(name -> fields.append(setter).append(JsonWriting.quoted(name))
                .append(", value(").append(JsonWriting.quoted(name)).append("))"));
        if (fields.length() == 0) {
            return "";
        }
        return form ? ".setForm(FormData.create()" + fields + ")" : fields.toString();
    }

    private static String valueOf(final String value) {
        final Matcher date = RELATIVE_DATE.matcher(value);
        if (!date.matches()) {
            return JsonWriting.quoted(value);
        }
        return "date(" + (date.group(1) == null ? "0" : Integer.parseInt(date.group(1).replace("+", ""))) + ")";
    }
}
