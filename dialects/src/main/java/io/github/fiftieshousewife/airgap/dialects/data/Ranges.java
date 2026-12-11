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
            final long from = numbers.get(at);
            ranges.add(end == at ? String.valueOf(from) : from + "-" + numbers.get(end));
            at = end + 1;
        }
        return String.join(",", ranges);
    }

    // A condition true of a row whose column holds one of the numbers, a number apart from a range among the others in
    // one list, so a state of many such costs H2 little to parse; false of every row if there are none. The column is
    // a BIGINT, as a table of kept versions holds it (see TableCsv#keptFrom)
    static Sql condition(final Sql column, final String ranges) {
        final List<Sql> apart = new ArrayList<>();
        final List<Sql> each = new ArrayList<>();
        for (final String range : only(ranges).split(",", -1)) {
            sorted(column, range, range.contains("-") ? each : apart);
        }
        if (!apart.isEmpty()) {
            each.add(Sql.of("{} IN ({})", column, Sql.joined(", ", apart)));
        }
        return each.isEmpty() ? Sql.of("1 = 0") : Sql.of("({})", Sql.joined(" OR ", each));
    }

    // A range as its condition, or a number apart as itself
    private static void sorted(final Sql column, final String range, final List<Sql> into) {
        final String[] ends = range.split("-", -1);
        if (ends.length > 1) {
            into.add(Sql.of("{} BETWEEN {} AND {}", column, number(ends[0]), number(ends[1])));
        } else if (!range.isEmpty()) {
            into.add(number(range));
        }
    }

    private static Sql number(final String text) {
        return Sql.number(Long.parseLong(text));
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
