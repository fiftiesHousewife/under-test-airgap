package io.github.fiftieshousewife.airgap.dialects;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

// A statement with each quoted string ('...', '' inside one being a quote, or Oracle's q'[...]') put aside, a marker
// in its place that no rule matches, so a rule can't change what a string holds; then put back, each as '...'.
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
            final QuotedString quoted = QuotedString.at(sql, start);
            text.append(sql, at, quoted.from).append(MARK).append(strings.size()).append(MARK);
            strings.add(quoted.text);
            at = quoted.end;
        }
        text.append(sql.substring(at));
        return new Strings(text.toString(), strings);
    }

    String restored(final String rewritten) {
        String restored = rewritten;
        for (int each = strings.size() - 1; each >= 0; each--) {
            restored = restored.replace(MARK + String.valueOf(each) + MARK, strings.get(each));
        }
        return restored;
    }
}
