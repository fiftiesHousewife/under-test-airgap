package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.ArrayList;
import java.util.List;

// Row numbers as ranges, 1-40,42, and back as a condition on a column: each number parsed, so only numbers reach SQL
final class Ranges {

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
    static String condition(final String column, final String ranges) {
        final List<String> each = new ArrayList<>();
        for (final String range : ranges.split(",", -1)) {
            if (!range.isEmpty()) {
                final String[] ends = range.split("-", -1);
                each.add("CAST(" + column + " AS BIGINT) BETWEEN " + Long.parseLong(ends[0]) + " AND "
                        + Long.parseLong(ends[ends.length - 1]));
            }
        }
        return each.isEmpty() ? "1 = 0" : "(" + String.join(" OR ", each) + ")";
    }
}
