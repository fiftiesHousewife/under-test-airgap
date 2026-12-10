package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.ArrayList;
import java.util.List;

// Row numbers as ranges, 1-40,42, and back as a condition on a column: each number parsed, so only numbers reach SQL.
// A state's ranges may end with the next value of the table's identity column as the state was met, 1-40,42#57
final class Ranges {

    static final char NEXT_ID = '#';

    private Ranges() {
    }

    // numbers: in ascending order
    static String of(final List<Long> numbers) {
        final List<String> ranges = new ArrayList<>();
        int at = 0;
        while (at < numbers.size()) {
            int end = at;
            while (end + 1 < numbers.size() && numbers.get(end + 1) == numbers.get(end) + 1) {
                end++;
            }
            ranges.add(end == at ? String.valueOf(numbers.get(at)) : numbers.get(at) + "-" + numbers.get(end));
            at = end + 1;
        }
        return String.join(",", ranges);
    }

    // A condition true of a row whose column holds one of the numbers; false of every row if there are none
    static Sql condition(final Sql column, final String ranges) {
        final List<Sql> each = new ArrayList<>();
        for (final String range : only(ranges).split(",", -1)) {
            if (!range.isEmpty()) {
                final String[] ends = range.split("-", -1);
                each.add(Sql.of("CAST({} AS BIGINT) BETWEEN {} AND {}", column, Sql.number(Long.parseLong(ends[0])),
                        Sql.number(Long.parseLong(ends[ends.length - 1]))));
            }
        }
        return each.isEmpty() ? Sql.of("1 = 0") : Sql.of("({})", Sql.joined(" OR ", each));
    }

    // The ranges, without the next identity value
    static String only(final String ranges) {
        final int next = ranges.indexOf(NEXT_ID);
        return next < 0 ? ranges : ranges.substring(0, next);
    }

    // The next identity value the ranges end with; 0 if none
    static long nextId(final String ranges) {
        final int next = ranges.indexOf(NEXT_ID);
        return next < 0 ? 0 : Long.parseLong(ranges.substring(next + 1));
    }
}
