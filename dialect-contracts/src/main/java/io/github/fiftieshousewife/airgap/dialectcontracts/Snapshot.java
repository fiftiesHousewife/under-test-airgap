package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * What migrations left in a database, a line each, sorted, read the same way from Postgres and from H2 standing in for
 * it, so the lines one has and the other hasn't are the differences: each table's columns (type, nullability,
 * default), primary key, foreign keys and indexes, through JDBC's metadata; unique constraints, sequences and each
 * change's record, through the standard catalog ({@link Catalog}); and every row ({@link Rows}). Liquibase's own
 * tables are left out, but the changes it recorded are in. Indexes behind a key or a constraint are left out, since
 * their names differ by design; so are sequences behind a generated column.
 */
@SuppressFBWarnings(value = "IMPROPER_UNICODE",
        justification = "Names from a database catalog, lower-cased in the root locale to compare, in a test")
public final class Snapshot {

    private final Connection connection;
    private final DatabaseMetaData metadata;
    private final String schema;
    private final Catalog catalog;
    private final Keys keys;
    private final LocalDateTime clockAfter;
    private final List<String> lines = new ArrayList<>();

    private Snapshot(final Connection connection, final Clock clock) throws SQLException {
        this.clockAfter = LocalDateTime.now(clock).minusDays(1);
        this.connection = connection;
        this.metadata = connection.getMetaData();
        this.schema = connection.getSchema();
        this.catalog = new Catalog(connection, schema);
        this.keys = new Keys(metadata, schema);
    }

    /**
     * @param connection the database, after its migrations
     * @return what they left, a line each, sorted
     * @throws SQLException if the database can't be read
     */
    public static List<String> of(final Connection connection) throws SQLException {
        return of(connection, Clock.systemUTC());
    }

    /**
     * @param connection the database, after its migrations
     * @param clock the time now, in the time zone both databases keep, so a time the migrations set from the clock is
     *     known as that
     * @return what they left, a line each, sorted
     * @throws SQLException if the database can't be read
     */
    public static List<String> of(final Connection connection, final Clock clock) throws SQLException {
        final Snapshot snapshot = new Snapshot(connection, clock);
        for (final String table : snapshot.tables()) {
            snapshot.table(table);
        }
        snapshot.lines.addAll(snapshot.catalog.lines());
        Collections.sort(snapshot.lines);
        return Collections.unmodifiableList(snapshot.lines);
    }

    private List<String> tables() throws SQLException {
        final List<String> tables = new ArrayList<>();
        try (ResultSet rows = metadata.getTables(null, schema, "%", new String[] {"TABLE"})) {
            while (rows.next()) {
                tables.add(rows.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
            }
        }
        tables.removeAll(Catalog.LIQUIBASE);
        return tables;
    }

    private void table(final String table) throws SQLException {
        lines.add("table " + table);
        columns(table);
        primaryKey(table);
        lines.addAll(keys.foreign(table));
        lines.addAll(keys.indexes(table, catalog.constraintNames()));
        lines.addAll(Rows.of(connection, table, clockAfter));
    }

    private void columns(final String table) throws SQLException {
        try (ResultSet rows = metadata.getColumns(null, schema, table, "%")) {
            while (rows.next()) {
                column(table, rows);
            }
        }
    }

    // The column the metadata's row is at: a line for it, and its sequence noted if it is generated
    private void column(final String table, final ResultSet rows) throws SQLException {
        final String column = rows.getString("COLUMN_NAME").toLowerCase(Locale.ROOT);
        final boolean generated = "YES".equals(rows.getString("IS_AUTOINCREMENT"));
        if (generated) {
            catalog.generated(table + "_" + column + "_seq");
        }
        lines.add("column " + table + "." + column + " " + typeOf(rows)
                + ("NO".equals(rows.getString("IS_NULLABLE")) ? " not null" : "")
                + (generated ? " generated" : Values.defaultOf(rows.getString("COLUMN_DEF"))));
    }

    private void primaryKey(final String table) throws SQLException {
        final Map<Integer, String> columns = new TreeMap<>();
        try (ResultSet rows = metadata.getPrimaryKeys(null, schema, table)) {
            while (rows.next()) {
                columns.put(rows.getInt("KEY_SEQ"), rows.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
        }
        if (!columns.isEmpty()) {
            lines.add("primary key " + table + " (" + String.join(", ", columns.values()) + ")");
        }
    }

    private static String typeOf(final ResultSet column) throws SQLException {
        return Types.of(column.getString("TYPE_NAME"), column.getInt("COLUMN_SIZE"), column.getInt("DECIMAL_DIGITS"));
    }
}
