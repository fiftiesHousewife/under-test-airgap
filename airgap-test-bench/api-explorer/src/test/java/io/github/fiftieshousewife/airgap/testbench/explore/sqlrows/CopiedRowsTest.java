package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "SQL_INJECTION_JDBC",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "An H2 database in memory, made for the test; statements built with Sql")
class CopiedRowsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final RowConditions CLIENT = RowConditions.builder().table("m_client").build();

    private static Connection database(final String name) throws SQLException {
        return DriverManager.getConnection(String.format(Locale.ROOT, "jdbc:h2:mem:%s;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/testbench/"
                + "explore/sqlrows/sqlrows.sql'", name), "sa", "");
    }

    private static String column(final Connection connection, final String column, final String id)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(Sql.of("SELECT {} FROM {} WHERE {} = {}", Sql.name(column),
                        Sql.name("m_client"), Sql.name("id"), Sql.number(Long.parseLong(id))).toString())) {
            return rows.next() ? rows.getString(1) : null;
        }
    }

    @Test
    @DisplayName("A row made copies a row the application made, never one made with SQL before it")
    void copiesARowTheApplicationMadeNotOneMadeWithSql() throws SQLException {
        try (Connection connection = database("copies")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            rows.make(CLIENT, "id");
            try (Statement statement = connection.createStatement()) {
                statement.execute(Sql.of("INSERT INTO {} ({}, {}, {}) VALUES (1, {}, {})", Sql.name("m_client"),
                        Sql.name("office_id"), Sql.name("account_no"), Sql.name("short_name"), Sql.text("APP-1"),
                        Sql.text("APPS")).toString());
            }
            final String id = rows.make(CLIENT, "id");

            assertThat(column(connection, "short_name", id)).isEqualTo("APPS");
        }
    }
}
