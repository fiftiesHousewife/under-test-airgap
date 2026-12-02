package io.github.fiftieshousewife.airgap.dialects.lexing;

// Where each kind of quoted text ends, after its closing quote; -1 for one never closed.
final class Strings {

    private Strings() {
    }

    // A string begun with the quote at the place given: '' inside it is a quote, and so is \' where backslashes escape
    static int stringEnd(final String sql, final int quote, final boolean backslashes) {
        int at = quote + 1;
        while (at < sql.length()) {
            final int step = step(sql, at, backslashes);
            if (step == 0) {
                return at + 1;
            }
            at += step;
        }
        return -1;
    }

    // How far past the character here to go, inside a string: 0 at its closing quote
    private static int step(final String sql, final int at, final boolean backslashes) {
        final char each = sql.charAt(at);
        if (each == '\\' && backslashes || sql.startsWith("''", at)) {
            return 2;
        }
        return each == '\'' ? 0 : 1;
    }

    // An identifier in double quotes, "" inside it being a quote
    static int quotedEnd(final String sql, final int quote) {
        int at = sql.indexOf('"', quote + 1);
        while (at >= 0 && sql.startsWith("\"\"", at)) {
            at = sql.indexOf('"', at + 2);
        }
        return at < 0 ? -1 : at + 1;
    }

    // A body in dollar quotes, $tag$ ... $tag$
    static int dollarQuotedEnd(final String sql, final int start, final String tag) {
        final int close = sql.indexOf(tag, start + tag.length());
        return close < 0 ? -1 : close + tag.length();
    }

    // A comment in /* */, which may hold others, as Postgres's do
    static int blockCommentEnd(final String sql, final int start) {
        int depth = 0;
        int at = start;
        do {
            final int change = depthChange(sql, at);
            depth += change;
            at += change == 0 ? 1 : 2;
        } while (depth > 0 && at < sql.length());
        return depth == 0 ? at : -1;
    }

    private static int depthChange(final String sql, final int at) {
        if (sql.startsWith("/*", at)) {
            return 1;
        }
        return sql.startsWith("*/", at) ? -1 : 0;
    }
}
