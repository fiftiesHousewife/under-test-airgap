package io.github.fiftieshousewife.airgap.localstart.explore.record;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The placeholder of a statement's shape that stands for a list. The agent's shape writes a list as one placeholder,
// IN (?), while the application binds a value for each of its items, so a run binds more values than the shape holds
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "SQL's words matched in any case, as SQL reads them")
final class ShapeLists {

    static final int NONE = -1;
    private static final Pattern LIST = Pattern.compile("\\bin\\s*\\(\\s*\\?\\s*\\)");

    private ShapeLists() {
    }

    // The index among the bound placeholders of the one list the shape holds; NONE if it holds none or several
    static int boundListAt(final String sql, final List<?> kinds) {
        final Matcher list = LIST.matcher(sql.toLowerCase(Locale.ROOT));
        if (!list.find()) {
            return NONE;
        }
        final int at = (int) sql.substring(0, sql.indexOf('?', list.start())).chars().filter(each -> each == '?')
                .count();
        return list.find() || at >= kinds.size() || !"param".equals(kinds.get(at)) ? NONE
                : (int) kinds.subList(0, at).stream().filter("param"::equals).count();
    }

    // The index in the shape's bound placeholders of a value bound at the index, with the extra values a list took
    static int shaped(final int bound, final int list, final int extra) {
        if (extra == 0 || bound <= list) {
            return bound;
        }
        return bound <= list + extra ? list : bound - extra;
    }
}
