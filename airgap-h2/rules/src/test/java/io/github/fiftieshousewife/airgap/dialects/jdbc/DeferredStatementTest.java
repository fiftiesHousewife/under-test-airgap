package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// A statement prepared while its table has no rows isn't skipped for its whole life: one H2 can prepare goes to H2 as
// it is, and changes the rows added before it runs; one H2 can't prepare does nothing while the table stays empty,
// and fails with H2's own error once it has rows.
class DeferredStatementTest {

    private static Connection standIn(final String name) throws Exception {
        return (Connection) new H2StandIns(DeferredStatementTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).connect(name, new Properties());
    }

    @Test
    void anUpdatePreparedOnAnEmptyTableChangesTheRowsAddedBeforeItRuns() throws Exception {
        try (Connection connection = standIn("deferred_compiles"); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE books (id INT, title VARCHAR(20))");
            try (PreparedStatement update = connection.prepareStatement("UPDATE books SET title = ? WHERE id = 1")) {
                statement.execute("INSERT INTO books VALUES (1, 'old')");
                update.setString(1, "new");
                assertThat(update.executeUpdate()).isEqualTo(1);
            }
        }
    }

    @Test
    void anUpdateH2CannotPrepareDoesNothingWhileItsTableIsEmptyAndFailsOnceItHasRows() throws Exception {
        try (Connection connection = standIn("deferred_rejected"); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE books (id INT, title VARCHAR(20))");
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE books SET title = no_such_function(title)")) {
                final int whileEmpty = update.executeUpdate();
                statement.execute("INSERT INTO books VALUES (1, 'old')");
                assertAll(
                        () -> assertThat(whileEmpty).isZero(),
                        () -> assertThatThrownBy(update::executeUpdate).isInstanceOf(SQLException.class)
                                .hasMessageContaining("no_such_function"));
            }
        }
    }
}
