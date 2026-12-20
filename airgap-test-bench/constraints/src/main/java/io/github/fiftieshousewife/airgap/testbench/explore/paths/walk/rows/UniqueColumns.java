package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The columns of a table that a unique index holds alone, read from the database's metadata
final class UniqueColumns {

    private UniqueColumns() {
    }

    // Each column a unique index of the table holds alone, with its size, the primary key left out
    static List<Column> of(final Connection db, final String table) {
        final List<Column> named = columns(db, table);
        return named.isEmpty() ? columns(db, table.toUpperCase(Locale.ROOT)) : named;
    }

    // Metadata matches a name exactly: the entity's own, as a database that keeps lower case holds it, else upper case
    private static List<Column> columns(final Connection db, final String t) {
        try {
            final DatabaseMetaData meta = db.getMetaData();
            return indexes(meta, t).values()
                    .stream()
                    .filter(columns -> columns.size() == 1)
                    .map(columns -> columns.get(0))
                    .filter(column -> !isKey(meta, t, column))
                    .map(column -> new Column(t, column, sizeOf(meta, t, column)))
                    .collect(Collectors.toList());
        } catch (SQLException e) {
            return Collections.emptyList();
        }
    }

    private static Map<String, List<String>> indexes(final DatabaseMetaData meta, final String table)
            throws SQLException {
        final Map<String, List<String>> byIndex = new HashMap<>();
        try (ResultSet r = meta.getIndexInfo(null, null, table, true, false)) {
            while (r.next()) {
                byIndex.computeIfAbsent(r.getString("INDEX_NAME"), ignoredIndex -> new ArrayList<>())
                        .add(r.getString("COLUMN_NAME"));
            }
        }
        return byIndex;
    }

    private static boolean isKey(final DatabaseMetaData meta, final String table, final String column) {
        try (ResultSet r = meta.getPrimaryKeys(null, null, table)) {
            while (r.next()) {
                if (column.equals(r.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
            return false;
        } catch (SQLException e) {
            return false;
        }
    }

    private static int sizeOf(final DatabaseMetaData meta, final String table, final String column) {
        try (ResultSet r = meta.getColumns(null, null, table, column)) {
            return r.next() ? r.getInt("COLUMN_SIZE") : Integer.MAX_VALUE;
        } catch (SQLException e) {
            return Integer.MAX_VALUE;
        }
    }

    // A unique column: its table, its name and how many characters it holds
    static final class Column {
        final String table;
        final String name;
        final int size;

        Column(final String table, final String name, final int size) {
            this.table = table;
            this.name = name;
            this.size = size;
        }
    }
}
