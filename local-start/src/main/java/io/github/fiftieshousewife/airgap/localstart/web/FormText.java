package io.github.fiftieshousewife.airgap.localstart.web;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Map;
import java.util.StringJoiner;

/** Text encoded as a form sends it, in UTF-8: one value, or each field as name=value joined by &amp;. */
public final class FormText {

    private FormText() {
    }

    /**
     * @param text a field's name or value
     * @return it encoded, a space as +
     */
    public static String encoded(final String text) {
        try {
            return URLEncoder.encode(text, "UTF-8");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException("UTF-8 is always supported", never);
        }
    }

    /**
     * @param values each field's value, by its name, in the order sent
     * @return the fields as a form's body or an address's query
     */
    public static String of(final Map<String, String> values) {
        final StringJoiner form = new StringJoiner("&");
        values.forEach((name, value) -> form.add(encoded(name) + "=" + encoded(value)));
        return form.toString();
    }
}
