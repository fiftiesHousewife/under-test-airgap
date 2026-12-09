package io.github.fiftieshousewife.airgap.dialects;

// One quoted string in a statement: where it begins and ends, and its text as an ordinary '...' string. Oracle's
// alternative quoting, q'[it's]' with any delimiter, becomes 'it''s', since H2 reads only the ordinary form; a q
// that ends a longer word, as in the name seq, starts no such string.
final class QuotedString {

    private static final String OPENING = "[{<(";
    private static final String CLOSING = "]}>)";

    final int from;
    final int end;
    final String text;

    private QuotedString(final int from, final int end, final String text) {
        this.from = from;
        this.end = end;
        this.text = text;
    }

    static QuotedString at(final String sql, final int quote) {
        final int close = alternativeEnd(sql, quote);
        if (close < 0) {
            final int end = ordinaryEnd(sql, quote);
            return new QuotedString(quote, end, sql.substring(quote, end));
        }
        final String body = sql.substring(quote + 2, close);
        return new QuotedString(quote - 1, close + 2, "'" + body.replace("'", "''") + "'");
    }

    // Where the alternative quoting begun at this quote closes, at its delimiter, or -1 if it isn't one
    private static int alternativeEnd(final String sql, final int quote) {
        if (!followsALoneQ(sql, quote) || quote + 2 >= sql.length()) {
            return -1;
        }
        final char opening = sql.charAt(quote + 1);
        final int pair = OPENING.indexOf(opening);
        final char closing = pair < 0 ? opening : CLOSING.charAt(pair);
        return sql.indexOf(closing + "'", quote + 2);
    }

    private static boolean followsALoneQ(final String sql, final int quote) {
        return quote > 0 && Character.toLowerCase(sql.charAt(quote - 1)) == 'q'
            && (quote == 1 || startsAWord(sql, quote - 2));
    }

    // Whether the character before a q lets the q begin a string: not a letter, digit or _, or N for a national string
    private static boolean startsAWord(final String sql, final int before) {
        final char each = sql.charAt(before);
        final boolean national = Character.toLowerCase(each) == 'n' && (before == 0 || !isWord(sql.charAt(before - 1)));
        return national || !isWord(each);
    }

    private static boolean isWord(final char each) {
        return Character.isLetterOrDigit(each) || each == '_' || each == '$' || each == '#';
    }

    // Where the ordinary string begun at this quote ends, after its closing quote; the statement's end if it has none
    private static int ordinaryEnd(final String sql, final int quote) {
        int at = quote + 1;
        while (at < sql.length() && !closesAt(sql, at)) {
            at += sql.charAt(at) == '\'' ? 2 : 1;
        }
        return Math.min(at + 1, sql.length());
    }

    // Whether a quote at this place closes the string: one not doubled
    private static boolean closesAt(final String sql, final int at) {
        return sql.charAt(at) == '\'' && (at + 1 >= sql.length() || sql.charAt(at + 1) != '\'');
    }
}
