package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A body as the explorer's behaviours hold it, each value as text by its field's path (a.b, items[0].c), and as the
 * JSON the graph chooses from: a whole number written with no fraction, an empty object or list as its JSON.
 */
public final class BodyTexts {

    private BodyTexts() {
    }

    /**
     * @param texts each value as text, by its field's path
     * @return the body as JSON values
     */
    public static Object nested(final Map<String, String> texts) {
        return JsonText.parse(NestedValues.with("{}", texts));
    }

    /**
     * @param body the body as JSON values
     * @return each value as text, by its field's path
     */
    public static Map<String, String> texts(final Object body) {
        final Map<String, String> texts = new LinkedHashMap<>();
        if (body instanceof Map) {
            ((Map<?, ?>) body).forEach((name, value) -> put(texts, String.valueOf(name), value));
        }
        return texts;
    }

    private static void put(final Map<String, String> texts, final String path, final Object value) {
        if (isFilled(value, Map.class)) {
            ((Map<?, ?>) value).forEach((name, inner) ->
                    put(texts, String.format(Locale.ROOT, "%s.%s", path, name), inner));
        } else if (isFilled(value, List.class)) {
            items(texts, path, (List<?>) value);
        } else if (value != null) {
            texts.put(path, text(value));
        }
    }

    // An object or a list that holds something, whose members are written each at its own path
    private static boolean isFilled(final Object value, final Class<?> type) {
        return type.isInstance(value) && !(value instanceof Map ? ((Map<?, ?>) value).isEmpty()
                : ((Collection<?>) value).isEmpty());
    }

    private static void items(final Map<String, String> texts, final String path, final List<?> items) {
        for (int index = 0; index < items.size(); index++) {
            put(texts, String.format(Locale.ROOT, "%s[%d]", path, index), items.get(index));
        }
    }

    private static String text(final Object value) {
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return value instanceof Map || value instanceof Collection ? JsonWriting.of(value) : String.valueOf(value);
    }
}
