package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The stand-in's schema, read from a connection's JDBC metadata: each table of the connection's schema, its columns
 * and its foreign keys. The metadata holds them in every H2 version. It holds no CHECK constraint, so those are read
 * from the catalog (see CatalogChecks).
 */
public final class Catalog {

    private static final String[] ORDINARY_TABLES = {"TABLE"};

    private final List<Table> found;

    private Catalog(final List<Table> found) {
        this.found = found;
    }

    /**
     * @param connection a connection to the stand-in database
     * @return its tables
     * @throws SQLException if the metadata can't be read
     */
    public static Catalog read(final Connection connection) throws SQLException {
        final DatabaseMetaData metadata = connection.getMetaData();
        final String schema = connection.getSchema();
        final List<Table> tables = new ArrayList<>();
        final Map<List<String>, String> checks = CatalogChecks.of(connection);
        for (final String table : tableNames(metadata, schema)) {
            final CatalogKeys keys = CatalogKeys.of(metadata, schema, table);
            final List<Column> columns = CatalogChecks.on(columns(metadata, schema, keys), table, checks);
            tables.add(new Table(table, columns, keys.foreignKeys(columns)));
        }
        return new Catalog(tables);
    }

    /** @return the tables, in the metadata's order */
    public List<Table> tables() {
        return Collections.unmodifiableList(found);
    }

    /** @return every foreign key of every table */
    public List<ForeignKey> foreignKeys() {
        return found.stream().flatMap(table -> table.getKeys().stream()).collect(Collectors.toList());
    }

    /** @return the tables' names */
    public Set<String> names() {
        return found.stream().map(Table::getName).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static List<String> tableNames(final DatabaseMetaData metadata, final String schema)
            throws SQLException {
        final List<String> names = new ArrayList<>();
        try (ResultSet rows = metadata.getTables(null, schema, "%", ORDINARY_TABLES)) {
            while (rows.next()) {
                names.add(rows.getString("TABLE_NAME"));
            }
        }
        return names;
    }

    private static List<Column> columns(final DatabaseMetaData metadata, final String schema, final CatalogKeys keys)
            throws SQLException {
        final Set<String> unique = keys.uniqueColumns();
        final Set<String> keyed = keys.keyedColumns();
        final Map<String, Column> columns = new LinkedHashMap<>();
        try (ResultSet rows = metadata.getColumns(null, schema, keys.tableName(), "%")) {
            while (rows.next()) {
                final String name = rows.getString("COLUMN_NAME");
                columns.put(name, Column.builder().name(name).type(rows.getString("TYPE_NAME"))
                        .size(rows.getInt("COLUMN_SIZE")).scale(rows.getInt("DECIMAL_DIGITS"))
                        .nullable(rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls)
                        .defaulted(rows.getString("COLUMN_DEF") != null)
                        .identity("YES".equals(rows.getString("IS_AUTOINCREMENT"))).unique(unique.contains(name))
                        .inUniqueKey(keyed.contains(name)).build());
            }
        }
        return new ArrayList<>(columns.values());
    }
}
