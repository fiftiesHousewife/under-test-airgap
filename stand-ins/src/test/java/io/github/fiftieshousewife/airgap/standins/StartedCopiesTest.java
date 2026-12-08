package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

// Each database the driver stands in for is kept as it is once the application has started, and reverted to it after
// a write, in any dialect, by a statement's own SQL or a prepared statement's. Only the tables that changed are put
// back, never H2's catalogs, which it can't write, and with no delete cascading; identity columns start again where
// they were; and after a change to the schema, the whole database is put back.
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

    @Test
    void putsBackWhatAPreparedStatementWrote() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_prepared");
                Statement statement = connection.createStatement()) {
            statement.execute("create table orders (id integer primary key)");
            AirgapDriver.keepEach();
            try (PreparedStatement insert = connection.prepareStatement("insert into orders values (?)")) {
                insert.setInt(1, 7);
                insert.executeUpdate();
            }
            AirgapDriver.restoreEach();
            assertThat(count(statement)).isZero();
        }
    }

    private static long lastChanged(final Statement statement, final String table) throws SQLException {
        try (PreparedStatement query = statement.getConnection().prepareStatement(
                "select last_modification from information_schema.tables where lower(table_name) = ?")) {
            query.setString(1, table);
            try (ResultSet rows = query.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    @Test
    void putsBackOnlyTheTablesThatChanged() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_only");
                Statement statement = connection.createStatement()) {
            statement.execute("create table customers (id integer primary key)");
            statement.execute("create table orders (id integer primary key)");
            AirgapDriver.keepEach();
            final long customers = lastChanged(statement, "customers");
            statement.execute("insert into orders values (3)");
            AirgapDriver.restoreEach();
            assertThat(lastChanged(statement, "customers")).isEqualTo(customers);
        }
    }

    @Test
    void keepsNoneOfPostgresCatalogsTables() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_catalog");
                Statement statement = connection.createStatement()) {
            statement.execute("create table customers (id integer primary key)");
            statement.execute("create table orders (id integer primary key)");
            AirgapDriver.keepEach();
            try (ResultSet kept = statement.executeQuery("select count(*) from information_schema.tables where"
                    + " upper(table_schema) = 'AIRGAP_BASELINE'")) {
                kept.next();
                assertThat(kept.getInt(1)).isEqualTo(2);
            }
        }
    }

    @Test
    void keepsTheRowsThatNameARowPutBack() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:oracle:orders_cascading");
                Statement statement = connection.createStatement()) {
            statement.execute("create table customers (id integer primary key, name varchar(9))");
            statement.execute("create table orders (id integer primary key,"
                    + " customer_id integer references customers (id) on delete cascade)");
            statement.execute("insert into customers values (1, 'Ann')");
            statement.execute("insert into orders values (1, 1)");
            AirgapDriver.keepEach();
            statement.execute("update customers set name = 'Bea'");
            AirgapDriver.restoreEach();
            assertThat(count(statement)).isOne();
        }
    }

    @Test
    void startsAnIdentityAgainWhereItWas() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_numbered");
                Statement statement = connection.createStatement()) {
            statement.execute("create table orders (id integer generated by default as identity primary key,"
                    + " name varchar(9))");
            statement.execute("insert into orders (name) values ('first')");
            AirgapDriver.keepEach();
            statement.execute("insert into orders (name) values ('second')");
            AirgapDriver.restoreEach();
            statement.execute("insert into orders (name) values ('again')");
            try (ResultSet again = statement.executeQuery("select id from orders where name = 'again'")) {
                again.next();
                assertThat(again.getInt(1)).isEqualTo(2);
            }
        }
    }

    @Test
    void putsTheWholeDatabaseBackAfterItsSchemaChanged() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_reshaped");
                Statement statement = connection.createStatement()) {
            statement.execute("create table orders (id integer primary key)");
            AirgapDriver.keepEach();
            statement.execute("alter table orders add column note varchar(9)");
            statement.execute("insert into orders values (1, 'added')");
            AirgapDriver.restoreEach();
            try (ResultSet columns = statement.executeQuery("select count(*) from information_schema.columns"
                    + " where lower(table_name) = 'orders'")) {
                columns.next();
                assertThat(columns.getInt(1) * 10 + count(statement)).isEqualTo(10);
            }
        }
    }
}
