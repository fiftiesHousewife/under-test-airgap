package io.github.fiftieshousewife.airgap.agentapi.json;

// A place in JSON text, and how to read its single values: strings, numbers, true, false and null. Read by scanning,
// so no text can make reading slow.
final class JsonCursor {

    private static final String ESCAPED = "\"\\/bfnrt";
    private static final String MEANING = "\"\\/\b\f\n\r\t";
    private static final String NUMBER_CHARACTERS = "+-0123456789.eE";
    private static final int HEX = 16;
    private static final int UNICODE_DIGITS = 4;
    private static final Object[][] WORDS = {{"true", Boolean.TRUE}, {"false", Boolean.FALSE}, {"null", null}};

    private final String text;
    private final boolean wholeAsLong;
    private int at;

    JsonCursor(final String text, final boolean wholeAsLong) {
        this.text = text;
        this.wholeAsLong = wholeAsLong;
    }

    boolean atEnd() {
        space();
        return at == text.length();
    }

    String string() {
        expect('"');
        final StringBuilder out = new StringBuilder();
        for (char c = next(); c != '"'; c = next()) {
            out.append(c == '\\' ? escape() : c);
        }
        return out.toString();
    }

    private char unicode() {
        final String digits = text.substring(Math.min(at, text.length()), Math.min(at + UNICODE_DIGITS, text.length()));
        at += UNICODE_DIGITS;
        if (digits.length() < UNICODE_DIGITS || !digits.chars().allMatch(digit -> Character.digit(digit, HEX) >= 0)) {
            throw wrong("a \\u escape needs four hex digits");
        }
        return (char) Integer.parseInt(digits, HEX);
    }

    private char escape() {
        final char c = next();
        if (c == 'u') {
            return unicode();
        }
        final int which = ESCAPED.indexOf(c);
        if (which < 0) {
            throw wrong("unknown escape \\" + c);
        }
        return MEANING.charAt(which);
    }

    Object literal() {
        for (final Object[] word : WORDS) {
            if (text.startsWith((String) word[0], at)) {
                at += ((String) word[0]).length();
                return word[1];
            }
        }
        return number();
    }

    private Number number() {
        final int start = at;
        while (at < text.length() && NUMBER_CHARACTERS.indexOf(text.charAt(at)) >= 0) {
            at++;
        }
        final String written = text.substring(start, at);
        try {
            return numberOf(written);
        } catch (NumberFormatException notANumber) {
            throw (IllegalArgumentException) wrong("expected a value").initCause(notANumber);
        }
    }

    private Number numberOf(final String written) {
        final Long whole = wholeAsLong ? whole(written) : null;
        return whole == null ? (Number) Double.valueOf(written) : (Number) whole;
    }

    // The number as a long, if it is written with no point or exponent and fits one; else null
    private static Long whole(final String written) {
        try {
            return Long.valueOf(written);
        } catch (NumberFormatException notWhole) {
            return null;
        }
    }

    void expect(final char c) {
        space();
        if (next() != c) {
            throw wrong("expected " + c);
        }
    }

    // After an entry: true at a comma, false at the closing bracket.
    boolean more(final char closing) {
        space();
        final char c = next();
        if (c != ',' && c != closing) {
            throw wrong("expected , or " + closing);
        }
        return c == ',';
    }

    // Whether the next character, after any space, is the one given; if so, it is read.
    boolean skip(final char c) {
        space();
        final boolean there = peek() == c;
        at += there ? 1 : 0;
        return there;
    }

    char peek() {
        space();
        if (at >= text.length()) {
            throw wrong("unexpected end");
        }
        return text.charAt(at);
    }

    private void space() {
        while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
            at++;
        }
    }

    private char next() {
        if (at >= text.length()) {
            throw wrong("unexpected end");
        }
        return text.charAt(at++);
    }

    IllegalArgumentException wrong(final String why) {
        return new IllegalArgumentException("not JSON at character " + at + ": " + why);
    }
}
