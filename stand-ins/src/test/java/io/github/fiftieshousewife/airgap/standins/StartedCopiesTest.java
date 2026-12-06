package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

// Each database the driver stands in for is kept as it is once the application has started, and put back as it was
// kept before each class of tests: rows written after are gone, and those there before are back, in any dialect.
class StartedCopiesTest {

    private static int count(final Statement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery("select count(*) from orders")) {
            rows.next();
            return rows.getInt(1);
        }
    }

    @Test
    void putsEachDatabaseBackAsItWasKept() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:oracle:orders_kept");
                Statement statement = connection.createStatement()) {
            statement.execute("create table orders (id integer primary key)");
            statement.execute("insert into orders values (1)");
            AirgapDriver.keepEach();
            statement.execute("insert into orders values (2)");
            statement.execute("delete from orders where id = 1");
            AirgapDriver.restoreEach();
            try (Connection again = DriverManager.getConnection("jdbc:airgap:oracle:orders_kept");
                    Statement after = again.createStatement();
                    ResultSet kept = after.executeQuery("select id from orders")) {
                kept.next();
                assertThat(kept.getInt(1) * 10 + count(after)).isEqualTo(11);
            }
        }
    }
}
