package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The values a row made with SQL starts from: a row of its table the application made, copied, never one made with SQL,
// with a fresh value in each unique column; with a fresh value too in each column of a unique key of several columns
// that isn't a foreign key; or, for a table with no such row, a filler in each column that may not be NULL, and in each
// foreign key that may, as the application's code may follow it: a foreign key the lowest value of the column it refers
// to, left NULL where that table has no row; a value the column needs, such as an enum's name, where the fillers have
// one; otherwise a number 1, a date the run's, a true-or-false false, text a short word cut to the column's size. A
// column the database fills, an identity, is left to it.
final class RowValues {

    private static final List<String> NUMBERS = Arrays.asList("NUMERIC", "DECIMAL", "DOUBLE", "REAL");

    private final RowQueries queries;
    private final Fillers fillers;
    private final MadeKeys made;

    RowValues(final RowQueries queries, final Fillers fillers, final MadeKeys made) {
        this.queries = queries;
        this.fillers = fillers;
        this.made = made;
    }

    Map<String, String> of(final Table table) throws SQLException {
        final Map<String, String> row = queries.row(copied(table));
        if (row.isEmpty()) {
            fill(table, row);
        }
        for (final Column column : table.getColumns()) {
            if (column.isIdentity()) {
                row.remove(column.getName());
            } else if (needsFresh(table, column)) {
                row.put(column.getName(), fresh(table, column));
            }
        }
        return row;
    }

    // A row not made with SQL, to copy
    private Sql copied(final Table table) {
        final Optional<Sql> notMade = made.notMadeIn(table);
        return notMade.isPresent()
                ? Sql.of("SELECT * FROM {} WHERE {} FETCH FIRST 1 ROWS ONLY", Sql.name(table.getName()), notMade.get())
                : Sql.of("SELECT * FROM {} FETCH FIRST 1 ROWS ONLY", Sql.name(table.getName()));
    }

    // A column unique on its own, or in a unique key of several columns and referring to no other table, so a fresh
    // value in it makes the key differ from the row's it was copied from, where a fresh value in a foreign key would
    // refer to no row
    private static boolean needsFresh(final Table table, final Column column) {
        return column.isUnique() || column.isInUniqueKey() && !table.keyOf(column.getName()).isPresent();
    }

    private void fill(final Table table, final Map<String, String> row) throws SQLException {
        for (final Column column : table.getColumns()) {
            if (isFilled(table, column)) {
                filled(table, column, row);
            }
        }
    }

    // The column's filler put in the row; a foreign key that may be NULL left out where its table has no row
    private void filled(final Table table, final Column column, final Map<String, String> row) throws SQLException {
        final String filler = filler(table, column);
        if (filler != null || !column.isNullable()) {
            row.put(column.getName(), filler);
        }
    }

    // A column that may not be NULL and the database doesn't fill, or a foreign key that may be
    private static boolean isFilled(final Table table, final Column column) {
        return column.isNullable() ? table.keyOf(column.getName()).isPresent()
                : !column.isDefaulted() && !column.isIdentity();
    }

    // The filler of a column, by its name in any case: text if the table has no such column, which the database refuses
    String fillerFor(final Table table, final String name) throws SQLException {
        final String named = TableColumns.nameOf(table, name);
        final Optional<Column> column = table.getColumns().stream().filter(each -> each.getName().equals(named))
                .findFirst();
        return column.isPresent() ? filler(table, column.get()) : "airgap";
    }

    private String filler(final Table table, final Column column) throws SQLException {
        final Optional<ForeignKey> key = table.keyOf(column.getName());
        if (key.isPresent()) {
            return queries.value(Sql.of("SELECT MIN({}) FROM {}", Sql.name(key.get().getReferredColumn()),
                    Sql.name(key.get().getRefersTo()))).orElse(null);
        }
        final Optional<String> needed = fillers.getColumns().valueFor(table.getName(), column.getName());
        return needed.isPresent() ? needed.get() : fit(byType(column.getType().toUpperCase(Locale.ROOT)),
                column.getSize());
    }

    private String byType(final String type) {
        if (isNumber(type)) {
            return "1";
        } else if (type.startsWith("TIMESTAMP")) {
            return fillers.getToday() + " 00:00:00";
        } else if (type.startsWith("DATE")) {
            return fillers.getToday().toString();
        }
        return "BOOLEAN".equals(type) ? "FALSE" : "airgap";
    }

    // A value no row of the table holds in the column: one above the highest number, or text holding the count of rows,
    // cut to the column's size
    private String fresh(final Table table, final Column column) throws SQLException {
        final Sql name = Sql.name(column.getName());
        final Sql from = Sql.name(table.getName());
        if (isNumber(column.getType().toUpperCase(Locale.ROOT))) {
            return queries.value(Sql.of("SELECT COALESCE(MAX({}), 0) + 1 FROM {}", name, from)).orElse("1");
        }
        final long count = Long.parseLong(queries.value(Sql.of("SELECT COUNT(*) + 1 FROM {}", from)).orElse("1"));
        final String fresh = "a" + Long.toString(count, Character.MAX_RADIX);
        return column.getSize() > 0 && fresh.length() > column.getSize()
                ? fresh.substring(fresh.length() - column.getSize()) : fresh;
    }

    // The text, cut to the column's size if it has one
    private static String fit(final String text, final int size) {
        return size > 0 && text.length() > size ? text.substring(0, size) : text;
    }

    private static boolean isNumber(final String type) {
        return type.contains("INT") || NUMBERS.stream().anyMatch(type::startsWith);
    }
}
