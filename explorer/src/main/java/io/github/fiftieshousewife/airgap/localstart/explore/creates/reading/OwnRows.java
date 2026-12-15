package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The rows a try's own INSERTs made, known by the values each bound: a row a query read back that holds every value
// an INSERT of the try bound into its table, two at least, is that INSERT's row, though the record holds no key it
// generated, as for an application whose framework reads the key its own way. A column an UPDATE of the try set in
// that table is left out of the match, as an application that logs each command gives the log's row its result and
// status before reading it back. A date and time matches whether written with a T or a space, with a Z or none
final class OwnRows {

    private static final int FEWEST_VALUES = 2;
    private static final Pattern WHERE = Pattern.compile("\\bwhere\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_TIME = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})[T ](\\d{2}:\\d{2}.*?)Z?$");
    private final List<Map<List<String>, String>> rows = new ArrayList<>();

    void inserted(final Map<List<String>, String> row) {
        if (row.size() >= FEWEST_VALUES) {
            rows.add(row);
        }
    }

    // The columns the UPDATE sets, those compared before its WHERE, no longer matched in its table's rows
    void updated(final Ran ran) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        if (!"update".equals(read.getKind()) || read.getTables().isEmpty()) {
            return;
        }
        final String table = LookupConditions.plain(read.getTables().get(0));
        final int where = placeholdersBeforeWhere(ran.getSql());
        read.getComparisons().stream().filter(each -> each.getPlaceholder() < where)
                .map(each -> TryReading.pair(table, each.getColumn().getColumn()))
                .forEach(column -> rows.forEach(row -> row.remove(column)));
        rows.removeIf(row -> row.size() < FEWEST_VALUES);
    }

    // The tables of which the row the query read is one the try's INSERTs made
    Set<String> tablesOf(final Got got) {
        final Map<List<String>, String> read = new HashMap<>();
        got.getValues().stream().filter(value -> value.getText() != null && value.getColumn().contains("."))
                .forEach(value -> read.put(columnOf(value), plain(value.getText())));
        return rows.stream().filter(row -> row.entrySet().stream()
                .allMatch(bound -> plain(bound.getValue()).equals(read.get(bound.getKey()))))
                .map(row -> row.keySet().iterator().next().get(0)).collect(Collectors.toSet());
    }

    private static int placeholdersBeforeWhere(final String sql) {
        final Matcher where = WHERE.matcher(sql);
        final String set = where.find() ? sql.substring(0, where.start()) : sql;
        return (int) set.chars().filter(each -> each == '?').count();
    }

    private static List<String> columnOf(final ReadValue value) {
        final int dot = value.getColumn().lastIndexOf('.');
        return TryReading.pair(value.getColumn().substring(0, dot), value.getColumn().substring(dot + 1));
    }

    private static String plain(final String text) {
        return DATE_TIME.matcher(text).replaceFirst("$1 $2").toLowerCase(Locale.ROOT);
    }
}
