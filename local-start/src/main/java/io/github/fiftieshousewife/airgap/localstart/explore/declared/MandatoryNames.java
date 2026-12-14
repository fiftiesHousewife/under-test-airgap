package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The names an operation's description gives as mandatory, as "Mandatory fields: entities" writes them, on the rest of
// that line or the line after, up to the optional ones; a word that is no field is passed by later, as the body's class
// holds no field of its name
final class MandatoryNames {

    private static final Pattern LISTED = Pattern.compile(
            "mandatory (?:fields?|parameters?)[ \\t]*:?[ \\t]*(?:\\n[ \\t]*)?([^\\n]*?)(?=optional|\\n|$)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private MandatoryNames() {
    }

    static List<String> in(final String description) {
        final List<String> names = new ArrayList<>();
        final Matcher listed = LISTED.matcher(description == null ? "" : description);
        while (listed.find()) {
            final Matcher name = NAME.matcher(listed.group(1));
            while (name.find()) {
                names.add(name.group());
            }
        }
        return names;
    }
}
