package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// A table's keys, from the metadata: each foreign key column and the table it refers to, and the columns of each
// unique index, the primary key's included
final class CatalogKeys {

    private final String table;
    private final Map<String, Map.Entry<String, String>> referred;
    private final Collection<List<String>> unique;

    private CatalogKeys(final String table, final Map<String, Map.Entry<String, String>> referred,
            final Collection<List<String>> unique) {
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
        return new CatalogKeys(table, referred, uniqueIndexes(metadata, schema, table));
    }

    String tableName() {
        return table;
    }

    // The columns a unique index holds on its own
    Set<String> uniqueColumns() {
        return unique.stream().filter(columns -> columns.size() == 1).map(columns -> columns.get(0))
                .collect(Collectors.toSet());
    }

    // Each unique index over several columns, in its columns' order, the indexes in order of their columns
    List<List<String>> together() {
        return unique.stream()
                .filter(columns -> columns.size() > 1)
                .sorted(Comparator.comparing(String::valueOf))
                .collect(Collectors.toList());
    }

    // The columns any unique index holds, alone or with others
    Set<String> keyedColumns() {
        return unique.stream().flatMap(List::stream).collect(Collectors.toSet());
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

    private static Collection<List<String>> uniqueIndexes(final DatabaseMetaData metadata, final String schema,
            final String table) throws SQLException {
        final Map<String, List<String>> byIndex = new HashMap<>();
        try (ResultSet rows = metadata.getIndexInfo(null, schema, table, true, false)) {
            while (rows.next()) {
                byIndex.computeIfAbsent(rows.getString("INDEX_NAME"), ignored -> new ArrayList<>())
                        .add(rows.getString("COLUMN_NAME"));
            }
        }
        return byIndex.values();
    }
}
