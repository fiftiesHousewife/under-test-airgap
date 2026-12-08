package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A request's JSON body as the values it holds, in order: an object as a map, an array as a list, a string as its
// text, and anything else, a number, true, false, null or a token the explorer wrote unquoted, as a BareValue. Text
// that isn't JSON throws an IllegalArgumentException or an IndexOutOfBoundsException.
final class JsonTree {

    private static final Pattern BARE = Pattern.compile("[-+.0-9a-zA-Z]++");
    private static final String ESCAPES = "\"\\/bfnrt";
    private static final String MEANT = "\"\\/\b\f\n\r\t";
    private static final int HEX = 16;
    private static final int UNICODE_DIGITS = 4;

    private final String text;
    private int at;

    private JsonTree(final String text) {
        this.text = text;
    }

    static Object of(final String text) {
        final JsonTree tree = new JsonTree(text);
        final Object value = tree.value();
        tree.spaces();
        if (tree.at != text.length()) {
            throw new IllegalArgumentException("more after the value at " + tree.at);
        }
        return value;
    }

    private Object value() {
        spaces();
        final Matcher token = Tokens.TOKEN.matcher(text).region(at, text.length());
        if (token.lookingAt()) {
            at = token.end();
            return new BareValue(token.group());
        }
        final char first = text.charAt(at);
        if (first == '{') {
            return object();
        }
        return first == '[' ? array() : stringOrBare(first);
    }

    private Object stringOrBare(final char first) {
        if (first == '"') {
            return string();
        }
        final Matcher bare = BARE.matcher(text).region(at, text.length());
        if (!bare.lookingAt() || !BareValue.isOne(bare.group())) {
            throw new IllegalArgumentException("no value at " + at);
        }
        at = bare.end();
        return new BareValue(bare.group());
    }

    private Map<String, Object> object() {
        final Map<String, Object> fields = new LinkedHashMap<>();
        at++;
        if (!closes('}')) {
            do {
                spaces();
                final String name = string();
                expect(':');
                fields.put(name, value());
            } while (separated('}'));
        }
        return fields;
    }

    private List<Object> array() {
        final List<Object> values = new ArrayList<>();
        at++;
        if (!closes(']')) {
            do {
                values.add(value());
            } while (separated(']'));
        }
        return values;
    }

    private String string() {
        expect('"');
        final StringBuilder read = new StringBuilder();
        for (char next = text.charAt(at++); next != '"'; next = text.charAt(at++)) {
            read.append(next == '\\' ? escaped() : next);
        }
        return read.toString();
    }

    private char escaped() {
        final char escape = text.charAt(at++);
        if (escape == 'u') {
            at += UNICODE_DIGITS;
            return (char) Integer.parseInt(text.substring(at - UNICODE_DIGITS, at), HEX);
        }
        final int known = ESCAPES.indexOf(escape);
        if (known < 0) {
            throw new IllegalArgumentException("an unknown escape at " + at);
        }
        return MEANT.charAt(known);
    }

    // After a value: true at a comma, false at the closing character, either consumed
    private boolean separated(final char closing) {
        spaces();
        final char next = text.charAt(at++);
        if (next != ',' && next != closing) {
            throw new IllegalArgumentException("neither a comma nor " + closing + " at " + at);
        }
        return next == ',';
    }

    private boolean closes(final char closing) {
        spaces();
        final boolean closed = text.charAt(at) == closing;
        at += closed ? 1 : 0;
        return closed;
    }

    private void expect(final char expected) {
        spaces();
        if (text.charAt(at++) != expected) {
            throw new IllegalArgumentException("no " + expected + " at " + at);
        }
    }

    private void spaces() {
        while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
            at++;
        }
    }

}
