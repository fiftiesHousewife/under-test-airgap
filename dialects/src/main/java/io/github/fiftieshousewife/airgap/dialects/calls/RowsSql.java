package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.List;
import java.util.stream.Collectors;

// The query H2 answers with a stub's rows: one SELECT a row, joined by UNION ALL, each value a text literal cast to its
// column's type and named as the column is, so each column's type is H2's own; a SELECT matching nothing for none.
// Names and types are as the reader checked them, and values are quoted, so the stub can't make H2 run other SQL.
final class RowsSql {

    private RowsSql() {
    }

    static String of(final Answer answer) {
        final List<String[]> columns = answer.getColumns();
        if (answer.getRows().isEmpty()) {
            return select(columns, null) + " WHERE 1 = 0";
        }
        return answer.getRows().stream().map(row -> select(columns, row)).collect(Collectors.joining(" UNION ALL "));
    }

    private static String select(final List<String[]> columns, final List<String> row) {
        final StringBuilder sql = new StringBuilder("SELECT ");
        for (int at = 0; at < columns.size(); at++) {
            sql.append(at == 0 ? "" : ", ").append(column(columns.get(at), row == null ? null : row.get(at)));
        }
        return sql.toString();
    }

    private static String column(final String[] nameAndType, final String value) {
        return "CAST(" + (value == null ? "NULL" : quoted(value)) + " AS " + nameAndType[1] + ") AS \""
                + nameAndType[0] + '"';
    }

    private static String quoted(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
