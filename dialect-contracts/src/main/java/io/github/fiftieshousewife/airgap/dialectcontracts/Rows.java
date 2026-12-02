package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

// Every row a table holds, a line each, its columns in order of name, each value as Values writes it, so the rows
// migrations seeded compare whatever order each database returns them in.
@SuppressFBWarnings(value = {"SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_INJECTION_JDBC"},
        justification = "A table name read from the database's own catalog, in a test")
final class Rows {

    private Rows() {
    }

    static List<String> of(final Connection connection, final String table, final LocalDateTime clockAfter)
            throws SQLException {
        final List<String> lines = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT * FROM " + table)) {
            final ResultSetMetaData columns = rows.getMetaData();
            while (rows.next()) {
                lines.add("row " + table + ": " + row(rows, columns, clockAfter));
            }
        }
        return lines;
    }

    private static String row(final ResultSet rows, final ResultSetMetaData columns, final LocalDateTime clockAfter)
            throws SQLException {
        final Map<String, String> values = new TreeMap<>();
        for (int column = 1; column <= columns.getColumnCount(); column++) {
            values.put(columns.getColumnLabel(column).toLowerCase(Locale.ROOT), Values.of(rows, column, clockAfter));
        }
        final StringBuilder row = new StringBuilder();
        values.forEach((name, value) -> row.append(row.length() == 0 ? "" : "; ").append(name).append('=')
                .append(value));
        return row.toString();
    }
}
