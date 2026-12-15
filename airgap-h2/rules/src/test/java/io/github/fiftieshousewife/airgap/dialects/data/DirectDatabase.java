package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// H2 itself, through a connection
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "SQL_INJECTION_JDBC",
        "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING"},
        justification = "Sql, built from constant templates and quoted parts, run on H2 in memory")
class DirectDatabase implements Database {

    private final Connection connection;

    DirectDatabase(final Connection connection) {
        this.connection = connection;
    }

    @Override
    public List<String[]> rows(final Sql sql, final int columns, final String... parameters) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int each = 0; each < parameters.length; each++) {
                statement.setString(each + 1, parameters[each]);
            }
            final List<String[]> rows = new ArrayList<>();
            try (ResultSet found = statement.executeQuery()) {
                while (found.next()) {
                    final String[] row = new String[columns];
                    for (int column = 0; column < columns; column++) {
                        row[column] = found.getString(column + 1);
                    }
                    rows.add(row);
                }
            }
            return rows;
        }
    }

    @Override
    public void run(final Sql sql) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql.toString());
        }
    }
}
