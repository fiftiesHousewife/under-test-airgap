package io.github.fiftieshousewife.airgap.dialects.written;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The rows a generated test expects a request to change in one table, compared with those it changed: each expected
 * row matches a different changed row that holds it (see {@link Row#holds}), and every changed row is matched. A
 * column the test doesn't name isn't compared, so the keys, dates and times a run makes afresh needn't be.
 */
public final class ExpectedRows {

    private final String table;
    private final List<Row> expected;

    private ExpectedRows(final String table, final List<Row> expected) {
        this.table = table;
        this.expected = expected;
    }

    /** @param table {@code <database>/<table>}, as each difference names it */
    public static ExpectedRows inTable(final String table) {
        return new ExpectedRows(table, new ArrayList<>());
    }

    /** @param rows each row expected, naming only the columns compared */
    public ExpectedRows expecting(final Row... rows) {
        final List<Row> all = new ArrayList<>(expected);
        all.addAll(Arrays.asList(rows));
        return new ExpectedRows(table, all);
    }

    /** @return a sentence for each expected row unmatched and each changed row unexpected; none if they agree */
    public List<String> differencesFrom(final List<Row> changed) {
        final List<Row> left = new ArrayList<>(changed);
        final List<String> differences = new ArrayList<>();
        for (final Row row : expected) {
            final Optional<Row> match = left.stream().filter(change -> change.holds(row)).findFirst();
            match.ifPresent(left::remove);
            if (!match.isPresent()) {
                differences.add(String.format(Locale.ROOT, "%s: expected a row %s", table, row));
            }
        }
        left.forEach(change -> differences.add(String.format(Locale.ROOT,
                "%s: unexpected row %s", table, change)));
        return differences;
    }
}
