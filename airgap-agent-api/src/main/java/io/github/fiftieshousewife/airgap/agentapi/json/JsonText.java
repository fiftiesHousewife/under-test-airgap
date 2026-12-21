package io.github.fiftieshousewife.airgap.agentapi.json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads JSON into maps (in the order written), lists, strings, numbers ({@link Double}, or {@link Long} for a whole
 * one when asked), booleans and {@code null}:
 * the loop's settings, the external systems list and each line of the agent's report. Written here so the plugin
 * brings no library into the builds that apply it.
 */
public final class JsonText {

    private final JsonCursor cursor;

    private JsonText(final String text, final boolean wholeAsLong) {
        this.cursor = new JsonCursor(text, wholeAsLong);
    }

    /**
     * @param text JSON
     * @return what it holds
     * @throws IllegalArgumentException if it isn't JSON, naming where
     */
    public static Object parse(final String text) {
        return read(new JsonText(text, false));
    }

    /**
     * Reads as {@link #parse(String)} does, but a number written with no point or exponent that fits a long as a
     * {@link Long}: for a request's body, whose ids and counts are whole numbers to send back as written.
     *
     * @param text JSON
     * @return what it holds
     * @throws IllegalArgumentException if it isn't JSON, naming where
     */
    public static Object parseKeepingWholeNumbers(final String text) {
        return read(new JsonText(text, true));
    }

    private static Object read(final JsonText reader) {
        final Object value = reader.value();
        if (!reader.cursor.atEnd()) {
            throw reader.cursor.wrong("more after the end");
        }
        return value;
    }

    private Object value() {
        final char c = cursor.peek();
        if (c == '{') {
            return object();
        }
        if (c == '[') {
            return array();
        }
        return c == '"' ? cursor.string() : cursor.literal();
    }

    private Map<String, Object> object() {
        final Map<String, Object> object = new LinkedHashMap<>();
        cursor.expect('{');
        if (cursor.skip('}')) {
            return object;
        }
        do {
            final String name = cursor.string();
            cursor.expect(':');
            object.put(name, value());
        } while (cursor.more('}'));
        return object;
    }

    private List<Object> array() {
        final List<Object> array = new ArrayList<>();
        cursor.expect('[');
        if (cursor.skip(']')) {
            return array;
        }
        do {
            array.add(value());
        } while (cursor.more(']'));
        return array;
    }
}
