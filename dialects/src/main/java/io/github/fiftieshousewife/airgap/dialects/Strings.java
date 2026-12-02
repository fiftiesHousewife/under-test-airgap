package io.github.fiftieshousewife.airgap.dialects;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

// A statement with each quoted string ('...', '' inside one being a quote) put aside, a marker in its place that no
// rule matches, so a rule can't change what a string holds; then put back.
final class Strings {

    private static final char MARK = '\u0000';

    @Getter
    private final String text;
    private final List<String> strings;

    private Strings(final String text, final List<String> strings) {
        this.text = text;
        this.strings = strings;
    }

    static Strings hidden(final String sql) {
        final StringBuilder text = new StringBuilder();
        final List<String> strings = new ArrayList<>();
        int at = 0;
        while (at < sql.length()) {
            final int start = sql.indexOf('\'', at);
            if (start < 0) {
                break;
            }
            final int end = endOf(sql, start);
            text.append(sql, at, start).append(MARK).append(strings.size()).append(MARK);
            strings.add(sql.substring(start, end));
            at = end;
        }
        text.append(sql.substring(at));
        return new Strings(text.toString(), strings);
    }

    // Where the string begun at start ends, after its closing quote; the statement's end if it has none
    private static int endOf(final String sql, final int start) {
        int at = start + 1;
        while (at < sql.length() && !closesAt(sql, at)) {
            at += sql.charAt(at) == '\'' ? 2 : 1;
        }
        return Math.min(at + 1, sql.length());
    }

    // Whether a quote at this place closes the string: one not doubled
    private static boolean closesAt(final String sql, final int at) {
        return sql.charAt(at) == '\'' && (at + 1 >= sql.length() || sql.charAt(at + 1) != '\'');
    }

    String restored(final String rewritten) {
        String restored = rewritten;
        for (int each = strings.size() - 1; each >= 0; each--) {
            restored = restored.replace(MARK + String.valueOf(each) + MARK, strings.get(each));
        }
        return restored;
    }
}
