package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Reads one JSON text from its start, keeping the place it has read to
final class JsonReader {

    private static final Map<Character, Character> ESCAPES = new HashMap<>();
    private static final List<String> WORDS = Arrays.asList("true", "false", "null");
    private static final List<Object> WORD_VALUES = Arrays.asList(true, false, null);
    private static final String ENDS_A_WORD = ",}] \n\r\t";
    private static final Pattern DECIMAL = Pattern.compile("[.eE]");

    static {
        ESCAPES.put('n', '\n');
        ESCAPES.put('t', '\t');
        ESCAPES.put('r', '\r');
        ESCAPES.put('b', '\b');
        ESCAPES.put('f', '\f');
    }

    private final String source;
    private int at;

    JsonReader(final String source) {
        this.source = source;
    }

    Object value() {
        skip();
        final char c = source.charAt(at);
        if (c == '{') {
            return object();
        }
        if (c == '[') {
            return list();
        }
        return c == '"' ? text() : word();
    }

    private Map<String, Object> object() {
        final Map<String, Object> m = new LinkedHashMap<>();
        if (opens('}')) {
            return m;
        }
        do {
            skip();
            final String k = (String) value();
            skip();
            at++;
            m.put(k, value());
            skip();
        } while (source.charAt(at++) != '}');
        return m;
    }

    private List<Object> list() {
        final List<Object> l = new ArrayList<>();
        if (opens(']')) {
            return l;
        }
        do {
            l.add(value());
            skip();
        } while (source.charAt(at++) != ']');
        return l;
    }

    private boolean opens(final char close) {
        at++;
        skip();
        if (source.charAt(at) != close) {
            return false;
        }
        at++;
        return true;
    }

    private Object word() {
        final int start = at;
        while (at < source.length() && ENDS_A_WORD.indexOf(source.charAt(at)) < 0) {
            at++;
        }
        final String t = source.substring(start, at);
        final int known = WORDS.indexOf(t);
        return known >= 0 ? WORD_VALUES.get(known) : number(t);
    }

    private static Object number(final String t) {
        return DECIMAL.matcher(t).find() ? (Object) Double.valueOf(t) : (Object) Long.valueOf(t);
    }

    private String text() {
        final StringBuilder b = new StringBuilder();
        at++;
        while (source.charAt(at) != '"') {
            final char ch = source.charAt(at++);
            b.append(ch == '\\' ? escaped() : ch);
        }
        at++;
        return b.toString();
    }

    private char escaped() {
        final char n = source.charAt(at++);
        if (n == 'u') {
            final char c = (char) Integer.parseInt(source.substring(at, at + 4), 16);
            at += 4;
            return c;
        }
        return ESCAPES.getOrDefault(n, n);
    }

    private void skip() {
        while (at < source.length() && Character.isWhitespace(source.charAt(at))) {
            at++;
        }
    }
}
