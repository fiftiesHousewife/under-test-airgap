package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The explorer's statements on a stand-in database, each built with Sql, so every name and value in it is quoted
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE",
    "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING"},
        justification = "Built with Sql, which quotes each name and value, on the stand-in's H2 database")
final class RowQueries {

    private final Connection connection;

    RowQueries(final Connection connection) {
        this.connection = connection;
    }

    // The first column of the query's first row, if it has one that isn't NULL
    Optional<String> value(final Sql query) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                query.toString())) {
            return rows.next() ? Optional.ofNullable(rows.getString(1)) : Optional.empty();
        }
    }

    // The first column of every row the query gives that isn't NULL
    Set<String> values(final Sql query) throws SQLException {
        final Set<String> values = new HashSet<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                query.toString())) {
            while (rows.next()) {
                Optional.ofNullable(rows.getString(1)).ifPresent(values::add);
            }
        }
        return values;
    }

    // The query's first row, each column's value as text by its name, or empty if it has no row
    Map<String, String> row(final Sql query) throws SQLException {
        final Map<String, String> row = new LinkedHashMap<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                query.toString())) {
            final ResultSetMetaData columns = rows.getMetaData();
            final boolean found = rows.next();
            for (int column = 1; found && column <= columns.getColumnCount(); column++) {
                row.put(columns.getColumnLabel(column), rows.getString(column));
            }
        }
        return row;
    }

    // Inserts the row, and gives the value the database gave the column, or empty if it gave none
    Optional<String> insert(final Sql insert, final String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(insert.toString(), new String[] {column})) {
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? Optional.ofNullable(keys.getString(1)) : Optional.empty();
            }
        }
    }

    // Inserts the row, its values as text by column, and gives the wanted column's value in it: the one the database
    // generated, else the one given
    String insertRow(final String table, final Map<String, String> row, final String wanted) throws SQLException {
        final List<Sql> names = new ArrayList<>();
        final List<Sql> written = new ArrayList<>();
        row.forEach((name, value) -> {
            names.add(Sql.name(name));
            written.add(value == null ? Sql.of("NULL") : Sql.text(value));
        });
        return insert(Sql.of("INSERT INTO {} ({}) VALUES ({})", Sql.name(table), Sql.joined(", ", names),
                Sql.joined(", ", written)), wanted).orElse(row.get(wanted));
    }

    // Runs the change, and gives the number of rows it changed
    int update(final Sql change) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate(change.toString());
        }
    }
}
