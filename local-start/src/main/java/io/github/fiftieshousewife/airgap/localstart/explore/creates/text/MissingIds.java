package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The fields whose value a failure names as the identifier of a row that doesn't exist, as "Code value with
 * identifier 10 does not exist" names the 10 a field sent, though it was the document's example and not a marker.
 */
public final class MissingIds {

    private static final Pattern MISSING = Pattern.compile(
            "\\b(?:identifier|id)\\s+'?([A-Za-z0-9_-]+)'?[^.]*?\\b(?:does not exist|not found|is not found)",
            Pattern.CASE_INSENSITIVE);

    private MissingIds() {
    }

    /**
     * @param text the failure's text
     * @param markers the markers the try sent, by field
     * @param sent the values the try sent, by field
     * @return the fields whose markers the text quotes (see FailureText#quoting), and each field whose value it names
     *     as a missing row's identifier
     */
    public static Set<String> orQuoted(final String text, final Map<String, String> markers,
            final Map<String, String> sent) {
        final Set<String> found = new LinkedHashSet<>(FailureText.quoting(text, markers));
        final Matcher missing = MISSING.matcher(text);
        while (missing.find()) {
            final String id = missing.group(1);
            sent.entrySet().stream().filter(each -> id.equals(each.getValue())).map(Map.Entry::getKey)
                    .forEach(found::add);
        }
        return found;
    }
}
