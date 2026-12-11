package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// A table's keys, from the metadata: each foreign key column and the table it refers to, and each column a unique
// index holds on its own, the primary key's included
final class CatalogKeys {

    private final String table;
    private final Map<String, Map.Entry<String, String>> referred;
    private final Set<String> unique;

    private CatalogKeys(final String table, final Map<String, Map.Entry<String, String>> referred,
            final Set<String> unique) {
        this.table = table;
        this.referred = referred;
        this.unique = unique;
    }

    static CatalogKeys of(final DatabaseMetaData metadata, final String schema, final String table)
            throws SQLException {
        final Map<String, Map.Entry<String, String>> referred = new HashMap<>();
        try (ResultSet rows = metadata.getImportedKeys(null, schema, table)) {
            while (rows.next()) {
                referred.put(rows.getString("FKCOLUMN_NAME"), new SimpleImmutableEntry<>(rows.getString("PKTABLE_NAME"),
                        rows.getString("PKCOLUMN_NAME")));
            }
        }
        return new CatalogKeys(table, referred, uniqueColumns(metadata, schema, table));
    }

    String tableName() {
        return table;
    }

    Set<String> uniqueColumns() {
        return unique;
    }

    List<ForeignKey> foreignKeys(final List<Column> columns) {
        final List<ForeignKey> keys = new ArrayList<>();
        columns.stream().filter(column -> referred.containsKey(column.getName()))
                .forEach(column -> keys.add(ForeignKey.builder().table(table).column(column.getName())
                        .refersTo(referred.get(column.getName()).getKey())
                        .referredColumn(referred.get(column.getName()).getValue()).nullable(column.isNullable())
                        .build()));
        return keys;
    }

    // The columns of each unique index that holds one column alone
    private static Set<String> uniqueColumns(final DatabaseMetaData metadata, final String schema,
            final String table) throws SQLException {
        final Map<String, List<String>> byIndex = new HashMap<>();
        try (ResultSet rows = metadata.getIndexInfo(null, schema, table, true, false)) {
            while (rows.next()) {
                byIndex.computeIfAbsent(rows.getString("INDEX_NAME"), ignored -> new ArrayList<>())
                        .add(rows.getString("COLUMN_NAME"));
            }
        }
        return byIndex.values().stream().filter(columns -> columns.size() == 1).map(columns -> columns.get(0))
                .collect(Collectors.toSet());
    }
}
