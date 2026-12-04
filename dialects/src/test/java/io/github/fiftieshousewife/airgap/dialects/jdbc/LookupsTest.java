package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// Whether a table has rows is asked in a way H2 reads in every mode, Oracle's and SQL Server's among them, which
// refuse LIMIT; and on the application's own session, so rows its open transaction wrote count.
class LookupsTest {

    @ParameterizedTest
    @ValueSource(strings = {"Oracle", "MSSQLServer", "PostgreSQL", "MySQL"})
    void seesWhetherATableHasRowsInEveryMode(final String mode) throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:lookups_" + mode + ";MODE=" + mode);
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE books (id INT)");
            final boolean emptyAtFirst = new Lookups(connection).isEmpty("books");
            connection.setAutoCommit(false);
            statement.execute("INSERT INTO books VALUES (1)");
            final boolean emptyOnceWritten = new Lookups(connection).isEmpty("books");
            connection.rollback();
            assertAll(
                    () -> assertThat(emptyAtFirst).isTrue(),
                    () -> assertThat(emptyOnceWritten).isFalse());
        }
    }

    // A table that can't be read isn't taken as empty, so a statement on it runs and says why itself
    @Test
    void takesATableItCannotReadAsNotEmpty() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:lookups_missing")) {
            assertThat(new Lookups(connection).isEmpty("no_such_table")).isFalse();
        }
    }
}
