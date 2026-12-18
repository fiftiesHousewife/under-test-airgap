package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import java.util.LinkedHashMap;
import java.util.Map;

/** A body of {@link SentValue}s as the texts it sends, and texts rewritten in place kept with their values' sources. */
public final class SentValues {

    private SentValues() {
    }

    /** @param body each field's value @return each field's text, in the body's order */
    public static Map<String, String> texts(final Map<String, SentValue> body) {
        final Map<String, String> texts = new LinkedHashMap<>();
        body.forEach((field, value) -> texts.put(field, value.getText()));
        return texts;
    }

    /**
     * @param body each field's value, changed in place
     * @param rewritten the body's texts, some rewritten, as a date is in another field's pattern; each value whose text
     *     changed is reshaped to it, keeping its source
     */
    public static void rewrite(final Map<String, SentValue> body, final Map<String, String> rewritten) {
        rewritten.forEach((field, text) -> {
            final SentValue value = body.get(field);
            if (value != null && !value.getText().equals(text)) {
                body.put(field, value.reshaped(text));
            }
        });
    }
}
