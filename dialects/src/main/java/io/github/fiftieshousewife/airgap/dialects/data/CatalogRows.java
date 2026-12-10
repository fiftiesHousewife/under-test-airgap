package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.List;
import java.util.regex.Pattern;

// A query of H2's catalog for one table, by its lowercased name: first with the name as H2 holds it in a database that
// lowercases names, which H2 answers from that table alone, then, only if no row matched, lowercasing each name, which
// H2 answers by building the rows of every table. The query lowercases the name in its first condition,
// LOWER(TABLE_NAME) = ?
final class CatalogRows {

    private static final Pattern LOWERED = Pattern.compile("LOWER\\(([\\w.]*TABLE_NAME)\\) = \\?");

    private final Database database;
    private final String table;

    CatalogRows(final Database database, final String table) {
        this.database = database;
        this.table = table;
    }

    List<String[]> of(final String query, final int columns) throws Exception {
        final List<String[]> exact = database.rows(LOWERED.matcher(query).replaceFirst("$1 = ?"), columns, table);
        return exact.isEmpty() ? database.rows(query, columns, table) : exact;
    }
}
