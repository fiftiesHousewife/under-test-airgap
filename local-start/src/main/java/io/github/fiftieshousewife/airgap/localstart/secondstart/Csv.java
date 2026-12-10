package io.github.fiftieshousewife.airgap.localstart.secondstart;

import java.util.ArrayList;
import java.util.List;

// The rows of a CSV file as H2's CSVWRITE writes them: each field quoted, a quote inside doubled, and a null left
// empty, unquoted, which reads as null
public final class Csv {

    private static final char QUOTE = '"';

    private Csv() {
    }

    public static List<List<String>> rows(final String text) {
        final String all = text.replace("\r\n", "\n");
        final List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        int at = 0;
        while (at < all.length()) {
            final int end = endOf(all, at);
            row.add(value(all.substring(at, end)));
            if (end >= all.length() || all.charAt(end) == '\n') {
                rows.add(row);
                row = new ArrayList<>();
            }
            at = end + 1;
        }
        return rows;
    }

    // Where the field starting at the place ends: its comma, its line's end, or the text's
    private static int endOf(final String all, final int at) {
        final int from = all.charAt(at) == QUOTE ? afterQuoted(all, at) : at;
        final int comma = all.indexOf(',', from);
        final int line = all.indexOf('\n', from);
        final int first = comma < 0 ? line : (line < 0 ? comma : Math.min(comma, line));
        return first < 0 ? all.length() : first;
    }

    private static int afterQuoted(final String all, final int open) {
        int close = all.indexOf(QUOTE, open + 1);
        while (close >= 0 && close + 1 < all.length() && all.charAt(close + 1) == QUOTE) {
            close = all.indexOf(QUOTE, close + 2);
        }
        return close < 0 ? all.length() : close + 1;
    }

    private static String value(final String field) {
        if (field.isEmpty()) {
            return null;
        }
        return field.charAt(0) == QUOTE ? field.substring(1, field.length() - 1).replace("\"\"", "\"") : field;
    }
}
