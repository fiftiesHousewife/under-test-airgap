package io.github.fiftieshousewife.airgap.dialects.lexing;

// Where each kind of quoted text ends, after its closing quote; -1 for one never closed.
final class Strings {

    private Strings() {
    }

    // A string begun with the quote at the place given (' or, in some dialects, "): the quote doubled inside it is
    // part of it, and so is a backslash and what follows where backslashes escape
    static int stringEnd(final String sql, final int quote, final boolean backslashes) {
        final String closing = String.valueOf(sql.charAt(quote));
        final String special = backslashes ? closing + "\\" : closing;
        int at = quote + 1;
        while (at < sql.length()) {
            final int step = step(sql, at, special);
            if (step == 0) {
                return at + 1;
            }
            at += step;
        }
        return -1;
    }

    // How far past the character here to go, inside a string closed by the first of the special characters, which
    // escapes with the second if it has one: 0 at its closing quote
    private static int step(final String sql, final int at, final String special) {
        final char each = sql.charAt(at);
        if (special.indexOf(each) > 0 || sql.startsWith(special.substring(0, 1) + special.charAt(0), at)) {
            return 2;
        }
        return each == special.charAt(0) ? 0 : 1;
    }

    // A string literal's value: the text between its first quote and its last, a quote doubled inside it made one,
    // so a prefix such as N or E, or a type name before it, is left out
    static String unquoted(final String literal) {
        final char quote = literal.indexOf('\'') >= 0 ? '\'' : '"';
        final int open = literal.indexOf(quote);
        final int close = literal.lastIndexOf(quote);
        return close <= open ? literal : literal.substring(open + 1, close).replace("" + quote + quote, "" + quote);
    }

    // An identifier in double quotes or backticks, the quote doubled inside it being part of it
    static int quotedEnd(final String sql, final int quote) {
        final char closing = sql.charAt(quote);
        int at = sql.indexOf(closing, quote + 1);
        while (at >= 0 && at + 1 < sql.length() && sql.charAt(at + 1) == closing) {
            at = sql.indexOf(closing, at + 2);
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
