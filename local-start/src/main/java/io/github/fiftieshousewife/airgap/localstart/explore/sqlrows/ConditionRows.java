package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Rows of a stand-in database that meet a lookup's conditions: one found, or one made with SQL. A row made starts
 * from a row of its table, or from fillers for an empty table (see {@link RowValues}); each of the lookup's
 * conditions then sets its column, and a column a join compares gets the value of a row of the other table that meets
 * the lookup's conditions on it.
 */
public final class ConditionRows {

    private final RowQueries queries;
    private final RowValues values;
    private final Map<String, Table> tables = new HashMap<>();

    /**
     * @param connection a connection to the stand-in database, over its H2 server
     * @param catalog the database's schema
     * @param today the run's date, for a date column of an empty table
     */
    public ConditionRows(final Connection connection, final Catalog catalog, final LocalDate today) {
        this(connection, catalog, Fillers.of(today));
    }

    /**
     * @param connection a connection to the stand-in database, over its H2 server
     * @param catalog the database's schema
     * @param fillers what a column of a row of an empty table is filled with
     */
    public ConditionRows(final Connection connection, final Catalog catalog, final Fillers fillers) {
        this.queries = new RowQueries(connection);
        this.values = new RowValues(queries, fillers);
        catalog.tables().forEach(table -> tables.put(table.getName().toLowerCase(Locale.ROOT), table));
    }

    /**
     * @param conditions what the row must meet
     * @param column the column whose value is wanted, such as its id
     * @return that column's value in the first row, by that value, that meets them, if any
     * @throws SQLException if the database can't be read
     */
    public Optional<String> find(final RowConditions conditions, final String column) throws SQLException {
        final Table table = table(conditions.getTable());
        final Sql name = Sql.name(columnOf(table, column));
        final List<Sql> met = met(table, conditions);
        return queries.value(met.isEmpty()
                ? Sql.of("SELECT {} FROM {} ORDER BY {} FETCH FIRST 1 ROWS ONLY", name, Sql.name(table.getName()), name)
                : Sql.of("SELECT {} FROM {} WHERE {} ORDER BY {} FETCH FIRST 1 ROWS ONLY", name,
                        Sql.name(table.getName()), Sql.joined(" AND ", met), name));
    }

    /**
     * @param conditions what the row must meet
     * @param column the column whose value is wanted, such as its id
     * @return that column's value in the row made
     * @throws SQLException if the row can't be made
     */
    public String make(final RowConditions conditions, final String column) throws SQLException {
        final Table table = table(conditions.getTable());
        final Map<String, String> row = values.of(table);
        conditions.getOwn().forEach((name, value) -> row.put(columnOf(table, name), value));
        for (final JoinedRow joined : conditions.getJoined()) {
            find(RowConditions.builder().table(joined.getTable()).own(joined.getConditions()).build(),
                    joined.getRefersTo()).ifPresent(value -> row.put(columnOf(table, joined.getColumn()), value));
        }
        final List<Sql> names = new ArrayList<>();
        final List<Sql> written = new ArrayList<>();
        row.forEach((name, value) -> {
            names.add(Sql.name(name));
            written.add(value == null ? Sql.of("NULL") : Sql.text(value));
        });
        final String wanted = columnOf(table, column);
        final String made = queries.insert(Sql.of("INSERT INTO {} ({}) VALUES ({})", Sql.name(table.getName()),
                Sql.joined(", ", names), Sql.joined(", ", written)), wanted).orElse(row.get(wanted));
        identityAbove(table, row.keySet());
        return made;
    }

    // An identity column the row was given a value in goes on above the column's highest value, so a row the
    // application makes later doesn't take the same one
    private void identityAbove(final Table table, final Set<String> given) throws SQLException {
        for (final Column each : table.getColumns()) {
            if (each.isIdentity() && given.contains(each.getName())) {
                final long next = Long.parseLong(queries.value(Sql.of("SELECT MAX({}) FROM {}",
                        Sql.name(each.getName()), Sql.name(table.getName()))).orElse("0")) + 1;
                queries.update(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}", Sql.name(table.getName()),
                        Sql.name(each.getName()), Sql.number(next)));
            }
        }
    }

    /**
     * Sets a column of the rows that meet the conditions to a value, as a check in the application's code needs it.
     *
     * @return the number of rows changed
     * @throws SQLException if the rows can't be changed
     */
    public int set(final RowConditions where, final String column, final String value) throws SQLException {
        final Table table = table(where.getTable());
        return queries.update(Sql.of("UPDATE {} SET {} = {} WHERE {}", Sql.name(table.getName()),
                Sql.name(columnOf(table, column)), Sql.text(value), Sql.joined(" AND ", met(table, where))));
    }

    // The lookup's conditions, as SQL: each column of the row equal to its value, and each joined column one of the
    // values of the other table's rows that meet the conditions on them
    private List<Sql> met(final Table table, final RowConditions conditions) {
        final List<Sql> met = new ArrayList<>();
        conditions.getOwn().forEach((name, value) -> met.add(Sql.of("{} = {}", Sql.name(columnOf(table, name)),
                Sql.text(value))));
        for (final JoinedRow joined : conditions.getJoined()) {
            final Table other = table(joined.getTable());
            final List<Sql> onOther = new ArrayList<>();
            joined.getConditions().forEach((name, value) -> onOther.add(Sql.of("{} = {}",
                    Sql.name(columnOf(other, name)), Sql.text(value))));
            met.add(Sql.of("{} IN (SELECT {} FROM {} WHERE {})", Sql.name(columnOf(table, joined.getColumn())),
                    Sql.name(columnOf(other, joined.getRefersTo())), Sql.name(other.getName()),
                    Sql.joined(" AND ", onOther)));
        }
        return met;
    }

    private Table table(final String name) {
        final Table table = tables.get(name.toLowerCase(Locale.ROOT));
        if (table == null) {
            throw new IllegalArgumentException("No table " + name + " in the stand-in's schema");
        }
        return table;
    }

    private static String columnOf(final Table table, final String name) {
        return table.getColumns().stream().map(Column::getName)
                .filter(each -> String.CASE_INSENSITIVE_ORDER.compare(each, name) == 0)
                .findFirst().orElse(name);
    }
}
