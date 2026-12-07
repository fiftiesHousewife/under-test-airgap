package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Map;
import java.util.StringJoiner;

// A behaviour's values as one form-encoded text, for a test to hand the generated Requests: each name and value
// encoded as a browser does, a space as %20, except a relative date and a given value, which Requests makes when the
// test runs (see RequestsForm).
final class FormText {

    private FormText() {
    }

    static String of(final Map<?, ?> behaviour) {
        final StringJoiner form = new StringJoiner("&");
        Values.map(behaviour, "values").forEach((name, value) -> form.add(encoded(String.valueOf(name)) + "="
                + valueOf(String.valueOf(value))));
        Values.texts(behaviour, "given").forEach(name -> form.add(encoded(name) + "=" + RequestsForm.GIVEN_VALUE));
        return form.toString();
    }

    private static String valueOf(final String value) {
        return RequestsForm.RELATIVE_DATE.matcher(value).matches() ? value : encoded(value);
    }

    private static String encoded(final String text) {
        try {
            return URLEncoder.encode(text, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException(never);
        }
    }
}
