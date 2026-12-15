package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// A table's columns as CSV holds them: a binary column as hex, read back from hex when loading and written as hex when
// writing out; any other as it is
final class BinaryAsHex {

    private BinaryAsHex() {
    }

    // columns: each as TableCsv reads it, schema, table, column, type and whether it is an identity
    static Sql each(final List<String[]> columns, final boolean loading) {
        return Sql.joined(", ", columns.stream().map(column -> expression(column, loading))
                .collect(Collectors.toList()));
    }

    private static Sql expression(final String[] column, final boolean loading) {
        final Sql name = Sql.name(column[2]);
        if (!isBinary(column)) {
            return name;
        }
        return loading ? Sql.of("HEXTORAW({})", name) : Sql.of("RAWTOHEX({}) AS {}", name, name);
    }

    private static boolean isBinary(final String[] column) {
        final String type = column[3].toUpperCase(Locale.ROOT);
        return type.startsWith("BINARY") || type.contains("BLOB");
    }
}
