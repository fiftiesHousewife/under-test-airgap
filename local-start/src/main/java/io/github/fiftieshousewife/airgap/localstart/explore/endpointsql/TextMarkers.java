package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.regex.Pattern;

/**
 * The form of the text markers {@link UniqueValueMarkers} makes, ag and four letters or digits, or that as an email
 * address, so a marker is known in a later process too, where the markers issued aren't; a number's or a date's form
 * is a real value's too, so only text is told apart.
 */
public final class TextMarkers {

    static final String START = "ag";
    private static final Pattern FORM = Pattern.compile(START + "[0-9a-z]{4}(?:@example\\.invalid)?");

    private TextMarkers() {
    }

    /** @return whether the value has a text marker's form */
    public static boolean hasTheForm(final String value) {
        return value != null && FORM.matcher(value).matches();
    }
}
