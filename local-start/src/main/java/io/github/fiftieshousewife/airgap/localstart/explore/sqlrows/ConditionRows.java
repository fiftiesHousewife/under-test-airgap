package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.TableColumns.nameOf;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Rows of a stand-in database that meet a lookup's conditions: one found, or one made with SQL. A row made starts
 * from a row of its table, or from fillers for an empty table (see {@link RowValues}); each of the lookup's
 * conditions then sets its column, and a column a join compares gets the value of a row of the other table that meets
 * the lookup's conditions on it. Its key is the database's, or a fresh value where the database generates none, and
 * a find leaves it out from then on, as it goes only to the field it was made for.
 */
public final class ConditionRows {

    private final RowQueries queries;
    private final RowValues values;
    private final MadeKeys keys;
    private final Map<String, Table> tables = new HashMap<>();
    private Set<String> madeIn = new HashSet<>();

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
        this.keys = new MadeKeys(queries);
        catalog.tables().forEach(table -> tables.put(table.getName().toLowerCase(Locale.ROOT), table));
    }

    /**
     * @param conditions what the row must meet
     * @param column the column whose value is wanted, such as its id
     * @return that column's value in the first row, by that value, that meets them, holds one and wasn't made with
     *     SQL, if any
     * @throws SQLException if the database can't be read
     */
    public Optional<String> find(final RowConditions conditions, final String column) throws SQLException {
        final Table table = table(conditions.getTable());
        final List<Sql> met = met(table, conditions);
        keys.notMade(table, nameOf(table, column)).ifPresent(met::add);
        met.add(Sql.of("{} IS NOT NULL", Sql.name(nameOf(table, column))));
        return first(table, met, column);
    }

    // The column's value in the first row, by that value, that meets the conditions, any row made with SQL included
    private Optional<String> first(final Table table, final List<Sql> met, final String column) throws SQLException {
        final Sql name = Sql.name(nameOf(table, column));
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
        conditions.getOwn().forEach((name, value) -> row.put(nameOf(table, name), value));
        for (final JoinedRow joined : conditions.getJoined()) {
            final Table other = table(joined.getTable());
            first(other, met(other, RowConditions.builder().table(joined.getTable()).own(joined.getConditions())
                    .build()), joined.getRefersTo()).ifPresent(value -> row.put(nameOf(table, joined.getColumn()),
                    value));
        }
        final String wanted = nameOf(table, column);
        final String made = queries.insertRow(table.getName(), row, wanted);
        madeIn.add(LookupConditions.plain(table.getName()));
        keys.identityAbove(table, row.keySet());
        keys.add(table, wanted, made);
        return made;
    }

    /**
     * Sets a column of the rows that meet the conditions to a value a check in the code needs, or else to its filler.
     *
     * @return the number of rows changed
     * @throws SQLException if the rows can't be changed
     */
    public int set(final RowConditions where, final String column, final String value) throws SQLException {
        final Table table = table(where.getTable());
        madeIn.add(LookupConditions.plain(table.getName()));
        return queries.update(Sql.of("UPDATE {} SET {} = {} WHERE {}", Sql.name(table.getName()),
                Sql.name(nameOf(table, column)), Sql.text(value == null ? values.fillerFor(table, column) : value),
                Sql.joined(" AND ", met(table, where))));
    }

    /** @param tables where to note each table it makes or sets a row in, by its name @return itself */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "Its tables are noted in the run's shared set")
    public ConditionRows notingIn(final Set<String> tables) {
        this.madeIn = tables;
        return this;
    }

    // The lookup's conditions, as SQL: each column of the row equal to its value, or NULL, and each joined column one
    // of the values of the other table's rows that meet the conditions on them
    private List<Sql> met(final Table table, final RowConditions conditions) throws SQLException {
        final List<Sql> met = new ArrayList<>();
        conditions.getOwn().forEach((name, value) -> met.add(TableColumns.equal(table, name, value)));
        for (final JoinedRow joined : conditions.getJoined()) {
            final Table other = table(joined.getTable());
            final List<Sql> onOther = new ArrayList<>();
            joined.getConditions().forEach((name, value) -> onOther.add(TableColumns.equal(other, name, value)));
            met.add(Sql.of("{} IN (SELECT {} FROM {} WHERE {})", Sql.name(nameOf(table, joined.getColumn())),
                    Sql.name(nameOf(other, joined.getRefersTo())), Sql.name(other.getName()),
                    Sql.joined(" AND ", onOther)));
        }
        return met;
    }

    // The table of the stand-in's schema, by its name in any case; one not in it, as in another schema, can't be read
    private Table table(final String name) throws SQLException {
        final Table table = tables.get(name.toLowerCase(Locale.ROOT));
        if (table == null) {
            throw new SQLException("No table " + name + " in the stand-in's schema");
        }
        return table;
    }
}
