package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.TableColumns.nameOf;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A row of the stand-in's schema found by a value one of its columns holds: its key, the value of its identity column,
 * else of the column another table's foreign key refers to; and its state, the values of its other columns but its
 * dates and times, which a change to the row writes again whatever the change is.
 */
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Tables' and columns' names matched ignoring case, as"
        + " SQL does")
public final class RowKeys {

    private static final Pattern WHEN = Pattern.compile("DATE|TIME");
    private final Catalog catalog;
    private final RowQueries queries;

    /**
     * @param connection the stand-in database
     * @param catalog its tables
     */
    public RowKeys(final Connection connection, final Catalog catalog) {
        this.catalog = catalog;
        this.queries = new RowQueries(connection);
    }

    /**
     * @param table the row's table
     * @param column the column the row was found by
     * @param value the value the column holds
     * @return the key of the first row holding it, if the table has a key and a row does
     * @throws SQLException if the row can't be read
     */
    public Optional<String> keyOf(final String table, final String column, final String value) throws SQLException {
        final Optional<Table> found = table(table);
        final Optional<String> key = found.flatMap(this::keyColumn);
        if (!key.isPresent()) {
            return Optional.empty();
        }
        return queries.value(Sql.of("SELECT {} FROM {} WHERE {} ORDER BY {} FETCH FIRST 1 ROWS ONLY",
                Sql.name(key.get()), Sql.name(found.get().getName()), TableColumns.equal(found.get(), column, value),
                Sql.name(key.get())));
    }

    /**
     * @param table the row's table
     * @param key the row's key
     * @return the values of its columns but its key, dates and times, by name; none if no row has the key
     * @throws SQLException if the row can't be read
     */
    public Map<String, String> stateOf(final String table, final String key) throws SQLException {
        final Optional<Table> found = table(table);
        final Optional<String> keyColumn = found.flatMap(this::keyColumn);
        if (!keyColumn.isPresent()) {
            return Collections.emptyMap();
        }
        final Set<String> kept = found.get().getColumns().stream().filter(column -> !isWhen(column)
                && !column.getName().equalsIgnoreCase(keyColumn.get())).map(Column::getName)
                .map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        final Map<String, String> state = new LinkedHashMap<>();
        queries.row(Sql.of("SELECT * FROM {} WHERE {}", Sql.name(found.get().getName()),
                TableColumns.equal(found.get(), keyColumn.get(), key))).forEach((name, value) -> {
                    if (kept.contains(name.toLowerCase(Locale.ROOT))) {
                        state.put(name.toLowerCase(Locale.ROOT), value);
                    }
                });
        return state;
    }

    /**
     * @return the values the table's column holds, in every row; none if the table isn't in the catalog
     * @throws SQLException if the rows can't be read
     */
    public Set<String> values(final String table, final String column) throws SQLException {
        final Optional<Table> found = table(table);
        if (!found.isPresent()) {
            return Collections.emptySet();
        }
        return queries.values(Sql.of("SELECT {} FROM {}", Sql.name(nameOf(found.get(), column)),
                Sql.name(found.get().getName())));
    }

    /**
     * @return the key of the table's row of the highest key, the one made last where keys count up; empty if none
     * @throws SQLException if the rows can't be read
     */
    public Optional<String> newestKey(final String table) throws SQLException {
        final Optional<Table> found = table(table);
        final Optional<String> key = found.flatMap(this::keyColumn);
        return key.isPresent() ? queries.value(Sql.of("SELECT {} FROM {} ORDER BY {} DESC FETCH FIRST 1 ROWS ONLY",
                Sql.name(key.get()), Sql.name(found.get().getName()), Sql.name(key.get()))) : Optional.empty();
    }

    private Optional<Table> table(final String name) {
        return catalog.tables().stream().filter(table -> table.getName().equalsIgnoreCase(name)).findFirst();
    }

    private Optional<String> keyColumn(final Table table) {
        final Optional<String> identity = table.getColumns().stream().filter(Column::isIdentity).map(Column::getName)
                .findFirst();
        return identity.isPresent() ? identity : catalog.foreignKeys().stream()
                .filter(key -> key.getRefersTo().equalsIgnoreCase(table.getName()))
                .map(ForeignKey::getReferredColumn).findFirst().map(column -> nameOf(table, column));
    }

    private static boolean isWhen(final Column column) {
        return WHEN.matcher(column.getType().toUpperCase(Locale.ROOT)).find();
    }
}
