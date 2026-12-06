package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// One behaviour as a test method: its exact request and status as the display name, its place in the class as its
// order, and a check of its status and where it ended. One that failed with a server error is written disabled, with
// why, so the gap is counted while the run passes.
final class TestMethod {

    private static final Pattern RELATIVE_DATE = Pattern.compile("\\{today([+-]\\d++)?+}");

    private TestMethod() {
    }

    static String of(final int order, final String name, final Map<?, ?> behaviour) {
        final String method = Values.text(behaviour, "method", "GET");
        final String address = Values.text(behaviour, "address", "/");
        final int status = Values.number(behaviour, "status", 0);
        final String request = method + " " + address;
        return "\n    @Test\n    @Order(" + order + ")\n"
                + "    @DisplayName(" + JsonWriting.quoted(request + ": " + Statuses.shown(status)) + ")\n"
                + disabled(request, status)
                + "    void " + name + "() {\n"
                + "        final Requests.Ended ended = requests.send(" + JsonWriting.quoted(method) + ", "
                + JsonWriting.quoted(address) + ", Requests.values(" + valuesOf(behaviour) + "));\n"
                + "        assertAll(() -> assertEquals(" + status + ", ended.status()),\n"
                + "                () -> assertEquals("
                + JsonWriting.quoted(Values.text(behaviour, "ended_at", address)) + ", ended.at()));\n    }\n";
    }

    private static String disabled(final String request, final int status) {
        return Statuses.isServerError(status) ? "    @Disabled(" + JsonWriting.quoted(request + " answered "
                + Statuses.shown(status) + " on H2 when the explorer sent it: see local start's H2 compatibility"
                + " verdicts for the statement H2 rejected") + ")\n" : "";
    }

    // Each value's name and its Java: as sent, a date made on the day the test runs, or a given value read then
    private static String valuesOf(final Map<?, ?> behaviour) {
        final StringBuilder values = new StringBuilder();
        Values.map(behaviour, "values").forEach((name, value) -> values.append(values.length() == 0 ? "" : ", ")
                .append(JsonWriting.quoted(String.valueOf(name))).append(", ").append(javaOf(String.valueOf(value))));
        Values.texts(behaviour, "given").forEach(name -> values.append(values.length() == 0 ? "" : ", ")
                .append(JsonWriting.quoted(name)).append(", Requests.given(").append(JsonWriting.quoted(name))
                .append(')'));
        return values.toString();
    }

    private static String javaOf(final String value) {
        final Matcher date = RELATIVE_DATE.matcher(value);
        if (!date.matches()) {
            return JsonWriting.quoted(value);
        }
        return "Requests.date(" + (date.group(1) == null ? "0" : Integer.parseInt(date.group(1).replace("+", "")))
                + ")";
    }
}
