package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.keys;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

// The small lending API's tables with each table's keys starting at its own hundred, the first table's at 100, so no
// two tables' keys meet and no key is a small number; a fresh database starts every table's at 1
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "SQL_INJECTION_JDBC",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "An H2 database in memory, made for the test; statements built with Sql from its own names")
final class OwnHundreds {

    private static final long HUNDRED = 100;

    private OwnHundreds() {
    }

    static SmallLending of(final SmallLending lending) throws SQLException {
        try (Connection connection = DriverManager.getConnection(String.format(Locale.ROOT,
                "jdbc:h2:mem:%s;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE", lending.databaseName()), "sa", "");
                Statement statement = connection.createStatement()) {
            long start = HUNDRED;
            for (final Table table : Catalog.read(connection).tables()) {
                for (final Column column : table.getColumns()) {
                    if (column.isIdentity()) {
                        statement.execute(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}",
                                Sql.name(table.getName()), Sql.name(column.getName()), Sql.number(start)).toString());
                        start += HUNDRED;
                    }
                }
            }
        }
        return lending;
    }
}
