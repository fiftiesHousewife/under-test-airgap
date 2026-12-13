package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// The errors of a 400 in the form a lending application's validator writes each it gathers about one resource: the
// field, the code it failed with under the resource's name, and the message for a person
public final class Errors {

    private final String resource;

    public Errors(final String resource) {
        this.resource = resource;
    }

    public Map<String, Object> mandatory(final String field) {
        return of(field, "cannot.be.blank", String.format(Locale.ROOT, "The parameter `%s` is mandatory.", field));
    }

    public Map<String, Object> outOfRange(final String field, final int least, final int most) {
        return of(field, "is.not.within.expected.range", String.format(Locale.ROOT,
                "The parameter `%s` must be between %d and %d.", field, least, most));
    }

    // A failure the validator gives only a code for, its message the code itself
    public Map<String, Object> failed(final String field, final String code) {
        return of(field, code, String.format(Locale.ROOT, "Failed data validation due to: %s.", code));
    }

    // A number the validator couldn't read, its code shared by every resource
    public Map<String, Object> invalidDecimal(final String field, final Object value) {
        return coded(field, "validation.msg.invalid.decimal.format", String.format(Locale.ROOT,
                "The parameter `%s` has value: %s which is invalid decimal value for provided locale of [en].", field,
                value));
    }

    public Map<String, Object> of(final String field, final String code, final String message) {
        return coded(field, String.format(Locale.ROOT, "validation.msg.%s.%s.%s", resource, field, code), message);
    }

    private static Map<String, Object> coded(final String field, final String code, final String message) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", message);
        error.put("defaultUserMessage", message);
        error.put("userMessageGlobalisationCode", code);
        error.put("parameterName", field);
        return error;
    }
}
