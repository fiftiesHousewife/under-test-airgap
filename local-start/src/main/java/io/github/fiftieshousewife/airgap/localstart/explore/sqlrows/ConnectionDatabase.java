package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// A stand-in database through the explorer's own connection to its server, as the dialects' work on its data needs it
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE",
    "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING"},
        justification = "Built with Sql, which quotes each name and value, on the stand-in's H2 database")
final class ConnectionDatabase implements Database {

    private final Connection connection;

    ConnectionDatabase(final Connection connection) {
        this.connection = connection;
    }

    @Override
    public List<String[]> rows(final Sql sql, final int columns, final String... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int at = 0; at < parameters.length; at++) {
                statement.setString(at + 1, parameters[at]);
            }
            try (ResultSet rows = statement.executeQuery()) {
                return firstColumns(rows, columns);
            }
        }
    }

    @Override
    public void run(final Sql sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql.toString());
        }
    }

    private static List<String[]> firstColumns(final ResultSet rows, final int columns) throws SQLException {
        final List<String[]> all = new ArrayList<>();
        while (rows.next()) {
            final String[] row = new String[columns];
            for (int column = 0; column < columns; column++) {
                row[column] = rows.getString(column + 1);
            }
            all.add(row);
        }
        return all;
    }
}
