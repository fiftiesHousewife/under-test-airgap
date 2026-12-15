package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// Where the dialect's database lets results be scrolled back (MySQL's driver reads them whole), a stand-in's plain
// statements' results can be moved back through, as an old application on MySQL does with beforeFirst() once it
// has read a row; where it doesn't (Postgres), H2's forward-only results stay so.
class ScrollingResultsTest {

    private static Connection standIn(final String dialect) throws Exception {
        return (Connection) new H2StandIns(ScrollingResultsTest.class.getClassLoader(), Dialect.named(dialect, null))
                .connect("scrolling_" + dialect, new Properties());
    }

    // Moves to the first row and back before it, as the application did; true if there is a first row again
    private static boolean movedAndBack(final ResultSet results) throws SQLException {
        results.next();
        results.beforeFirst();
        return results.next();
    }

    @Test
    void letsResultsBeScrolledBackWhereTheDatabaseDoes() throws Exception {
        try (Connection mysql = standIn("mysql"); Statement statement = mysql.createStatement();
                Connection postgres = standIn("postgresql"); Statement forward = postgres.createStatement()) {
            statement.execute("CREATE TABLE books (id INT)");
            statement.execute("INSERT INTO books VALUES (1)");
            forward.execute("CREATE TABLE books (id INT)");
            forward.execute("INSERT INTO books VALUES (1)");
            try (ResultSet all = statement.executeQuery("SELECT * FROM books");
                    PreparedStatement byId = mysql.prepareStatement("SELECT * FROM books WHERE id = ?");
                    ResultSet onward = forward.executeQuery("SELECT * FROM books")) {
                byId.setInt(1, 1);
                try (ResultSet one = byId.executeQuery()) {
                    assertAll(
                            () -> assertThat(movedAndBack(all)).isTrue(),
                            () -> assertThat(movedAndBack(one)).isTrue(),
                            () -> assertThatThrownBy(() -> movedAndBack(onward)).isInstanceOf(SQLException.class));
                }
            }
        }
    }
}
