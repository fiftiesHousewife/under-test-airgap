package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A behaviour's body as JSON, where a number the test gives at run time stands unquoted as {given.officeId}: each such
// token is quoted with a marker to parse, and unquoted again once the body is written
final class TemplateBody {

    private static final Pattern UNQUOTED = Pattern.compile("(?<![\"\\w])(\\{(?:given\\.[^}\"]+|today(?:[+-]\\d+)?)})");
    private static final Pattern MARKED = Pattern.compile("\"airgap-unquoted:(\\{[^\"]+})\"");

    private TemplateBody() {
    }

    static Object parsed(final String body) {
        return JsonText.parse(UNQUOTED.matcher(body).replaceAll("\"airgap-unquoted:$1\""));
    }

    static String written(final Object body) {
        final Matcher marked = MARKED.matcher(JsonWriting.of(body));
        final StringBuffer written = new StringBuffer();
        while (marked.find()) {
            marked.appendReplacement(written, Matcher.quoteReplacement(marked.group(1)));
        }
        return marked.appendTail(written).toString();
    }
}
