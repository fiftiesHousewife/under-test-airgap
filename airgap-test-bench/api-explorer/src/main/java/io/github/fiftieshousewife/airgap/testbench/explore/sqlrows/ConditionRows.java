package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import static io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.TableColumns.nameOf;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SqlNames;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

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
    private final SchemaTables tables;
    private final Connection connection;
    private BiConsumer<String, String> written = (ignoredTable, ignoredKey) -> { };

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
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The run's connection, its tables' states written"
            + " out through it")
    public ConditionRows(final Connection connection, final Catalog catalog, final Fillers fillers) {
        this.queries = new RowQueries(connection);
        this.keys = new MadeKeys(queries);
        this.values = new RowValues(queries, fillers, keys);
        this.tables = new SchemaTables(catalog);
        this.connection = connection;
    }

    /**
     * @param conditions what the row must meet
     * @param column the column whose value is wanted, such as its id
     * @return that column's value in the first row, by that value, that meets them, holds one and wasn't made with
     *     SQL, if any
     * @throws SQLException if the database can't be read
     */
    public Optional<String> find(final RowConditions conditions, final String column) throws SQLException {
        final Table table = tables.table(conditions.getTable());
        final List<Sql> met = tables.met(table, conditions);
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
        final Table table = tables.table(conditions.getTable());
        final Map<String, String> row = values.of(table);
        conditions.getOwn().forEach((name, value) -> row.put(nameOf(table, name), value));
        for (final JoinedRow joined : conditions.getJoined()) {
            final Table other = tables.table(joined.getTable());
            first(other, tables.met(other, RowConditions.builder().table(joined.getTable()).own(joined.getConditions())
                    .build()), joined.getRefersTo()).ifPresent(value -> row.put(nameOf(table, joined.getColumn()),
                    value));
        }
        final String wanted = nameOf(table, column);
        final String made = queries.insertRow(table.getName(), row, wanted);
        written.accept(table.getName(), made);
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
        final Table table = tables.table(where.getTable());
        final int changed = queries.update(Sql.of("UPDATE {} SET {} = {} WHERE {}", Sql.name(table.getName()),
                Sql.name(nameOf(table, column)), Sql.text(value == null ? values.fillerFor(table, column) : value),
                Sql.joined(" AND ", tables.met(table, where))));
        written.accept(table.getName(), null);
        return changed;
    }

    /**
     * @param noted told of each row it makes, by its table's plain name and its key, and of each table it sets rows
     *     in, with no key
     * @param record the SQL record, beside which each such table's state is written out (see WrittenOut)
     * @return itself
     */
    public ConditionRows notingIn(final BiConsumer<String, String> noted, final File record) {
        final WrittenOut out = new WrittenOut(connection, record);
        this.written = (table, key) -> {
            noted.accept(SqlNames.plain(table), key);
            out.table(table);
        };
        return this;
    }
}
