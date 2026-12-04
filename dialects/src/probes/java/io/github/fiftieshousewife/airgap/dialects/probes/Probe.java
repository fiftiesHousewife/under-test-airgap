package io.github.fiftieshousewife.airgap.dialects.probes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

// What a probe asks H2: a new database in memory in one of H2's modes, a statement run, the first column of the first
// row a query answers, or the error code H2 refuses a statement with.
@SuppressFBWarnings(value = "SQL_INJECTION_JDBC",
        justification = "The probes' own statements, on databases in memory made for them")
final class Probe {

    private static final AtomicInteger DATABASES = new AtomicInteger();

    private Probe() {
    }

    static String url(final String mode) {
        return "jdbc:h2:mem:probe" + DATABASES.incrementAndGet() + ";MODE=" + mode;
    }

    static Connection connect(final String mode) throws SQLException {
        return DriverManager.getConnection(url(mode));
    }

    static void run(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    // The first column of the first row, as text; null if there is no row
    static String answer(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            return rows.next() ? rows.getString(1) : null;
        }
    }

    // H2's error code refusing the statement, or 0 if it ran
    static int refusal(final Connection connection, final String sql) {
        try {
            run(connection, sql);
            return 0;
        } catch (SQLException refused) {
            return refused.getErrorCode();
        }
    }
}
