package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A value an operation's prose gives a parameter, for one its schema gives none: the first written as name=value in
// its description or summary, as an example request (centers/template?officeId=2) or a word in backticks
// (command=`undo`) writes it. Many APIs list a parameter's accepted values only there, and any other value is
// rejected, so the explorer could never get past it.
final class ProseValues {

    private static final String VALUE = "\\s*=\\s*[`'\"]?([\\w.,:-]+)";

    private ProseValues() {
    }

    static String of(final String prose, final String name) {
        if (name.isEmpty()) {
            return "";
        }
        final Matcher value = Pattern.compile("(?<![\\w.])" + Pattern.quote(name) + VALUE).matcher(prose);
        return value.find() ? value.group(1) : "";
    }
}
