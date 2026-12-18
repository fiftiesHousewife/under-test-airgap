package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// The small lending API's tables with each table's keys starting at its own hundred, the first table's at 100, so no
// two tables' keys meet and no key is a small number; a fresh database starts every table's at 1
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "SQL_INJECTION_JDBC",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "An H2 database in memory, made for the test; statements built with Sql from its own names")
final class OwnHundreds {

    private static final int HUNDRED = 100;

    private OwnHundreds() {
    }

    static SmallLending of(final SmallLending lending) throws SQLException {
        try (Connection connection = DriverManager.getConnection(String.format(Locale.ROOT,
                "jdbc:h2:mem:%s;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE", lending.databaseName()), "sa", "");
                Statement statement = connection.createStatement()) {
            final List<List<String>> keys = identities(connection);
            for (int at = 0; at < keys.size(); at++) {
                statement.execute(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}",
                        Sql.name(keys.get(at).get(0)), Sql.name(keys.get(at).get(1)), Sql.number((at + 1L) * HUNDRED))
                        .toString());
            }
        }
        return lending;
    }

    // Each table's identity column, as table and column, in the order the database lists them
    private static List<List<String>> identities(final Connection connection) throws SQLException {
        final List<List<String>> identities = new ArrayList<>();
        try (ResultSet columns = connection.getMetaData().getColumns(null, "public", "%", "%")) {
            while (columns.next()) {
                if ("YES".equals(columns.getString("IS_AUTOINCREMENT"))) {
                    identities.add(List.of(columns.getString("TABLE_NAME"), columns.getString("COLUMN_NAME")));
                }
            }
        }
        return identities;
    }
}
