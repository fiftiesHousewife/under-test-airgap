package example.airgap.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

// A program that sends SQL to an H2 database of its own, as an application with an embedded database does: a table
// made, rows inserted with their values written in and bound, a query, a batch, and a statement H2 rejects.
public final class SqlStatements {

    private SqlStatements() {
    }

    public static void main(final String... arguments) throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:recorded");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE orders (id BIGINT PRIMARY KEY, status VARCHAR(10), note VARCHAR(50))");
            statement.executeUpdate("INSERT INTO orders VALUES (1, 'open', 'card 4111 1111 1111 1111')");
            statement.executeUpdate("INSERT INTO orders VALUES (2, 'shipped', 'a secret note')");
            insertBound(connection);
            statement.addBatch("UPDATE orders SET status = 'closed' WHERE id = 1");
            statement.executeBatch();
            readByName(statement, connection);
            rejected(statement);
        }
    }

    private static void insertBound(final Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO orders VALUES (?, ?, ?)")) {
            insert.setLong(1, 3);
            insert.setString(2, "open");
            insert.setString(3, "kept private, never recorded");
            insert.executeUpdate();
            insert.setObject(1, 4L);
            insert.setString(2, "open");
            insert.setNull(3, Types.VARCHAR);
            insert.executeUpdate();
        }
    }

    private static void readByName(final Statement statement, final Connection connection) throws SQLException {
        try (ResultSet orders = statement.executeQuery("SELECT * FROM orders WHERE status IN ('open', 'closed')")) {
            while (orders.next()) {
                orders.getLong("id");
                orders.getString("status");
            }
        }
        try (PreparedStatement byId = connection.prepareStatement("SELECT * FROM orders WHERE id = ?")) {
            byId.setLong(1, 3);
            try (ResultSet order = byId.executeQuery()) {
                while (order.next()) {
                    order.getString("note");
                }
            }
        }
    }

    private static void rejected(final Statement statement) {
        try (ResultSet invoices = statement.executeQuery("SELECT total FROM invoices")) {
            if (invoices.next()) {
                throw new IllegalStateException("H2 has no invoices table, so this query is rejected");
            }
        } catch (SQLException expected) {
            // H2 rejects the query, as this program means it to
        }
    }
}
