package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import io.github.fiftieshousewife.airgap.localstart.openapi.errors.Rejections;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fields an API document lists that the application rejected: alone, or only beside the other fields this holds, with
 * the values sent and the application's error (see the decision record on a field an API document lists that the
 * application rejects).
 */
public final class Rejection {

    private final Map<String, String> fields;
    private final Map<String, String> beside;
    private final String message;

    private Rejection(final Map<String, String> fields, final Map<String, String> beside, final String message) {
        this.fields = fields;
        this.beside = beside;
        this.message = message;
    }

    static Rejection of(final Map.Entry<List<String>, List<String>> found, final Map<String, String> sent,
            final String message) {
        return new Rejection(valuesOf(found.getKey(), sent), valuesOf(found.getValue(), sent), message);
    }

    // Whether the error is about the fields found: it names one of them, or names no field
    static boolean isAbout(final Map.Entry<List<String>, List<String>> found, final String message) {
        final List<String> fields = new ArrayList<>(found.getKey());
        fields.addAll(found.getValue());
        return !found.getKey().isEmpty()
                && (Rejections.firstNamed(message).isEmpty() || Rejections.namesAny(message, fields));
    }

    private static Map<String, String> valuesOf(final List<String> names, final Map<String, String> sent) {
        final Map<String, String> values = new LinkedHashMap<>();
        names.stream().filter(sent::containsKey).forEach(name -> values.put(name, sent.get(name)));
        return values;
    }

    /** @return the fields rejected, each with the value sent */
    public Map<String, String> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    /** @return the fields they were rejected beside, each with the value sent; none if rejected alone */
    public Map<String, String> getBeside() {
        return Collections.unmodifiableMap(beside);
    }

    public String getMessage() {
        return message;
    }

    // Whether the other holds the same fields, rejected beside the same others, whatever values were sent
    boolean isOfTheSameFields(final Rejection other) {
        return fields.keySet().equals(other.fields.keySet()) && beside.keySet().equals(other.beside.keySet());
    }
}
