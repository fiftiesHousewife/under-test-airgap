package example.airgap.jdbc;

import io.github.fiftieshousewife.airgap.agent.SuppressForbidden;
import io.github.fiftieshousewife.airgap.agent.readonly.ReadOnlyThreads;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicReference;

// A program that marks its thread as one that may only read, as the explorer's solve does, and sends each kind of
// statement through H2, printing what became of each: on the marked thread, and on another thread meanwhile
public final class ReadOnlyStatements {

    private ReadOnlyStatements() {
    }

    @SuppressForbidden("A program the test starts; the test reads what it prints, a line for each statement")
    public static void main(final String... arguments) throws SQLException, InterruptedException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:readonly;DB_CLOSE_DELAY=-1");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE loan (id INT PRIMARY KEY)");
            ReadOnlyThreads.started();
            try {
                sendWhileMarked(connection, statement);
            } finally {
                ReadOnlyThreads.ended();
            }
            System.out.println("insert after\t"
                    + outcome(() -> statement.executeUpdate("INSERT INTO loan VALUES (3)")));
            try (ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM loan")) {
                rows.next();
                System.out.println("rows\t" + rows.getInt(1));
            }
        }
    }

    @SuppressForbidden("A program the test starts; the test reads what it prints, a line for each statement")
    private static void sendWhileMarked(final Connection connection, final Statement statement)
            throws InterruptedException {
        System.out.println("query\t" + outcome(() -> statement.executeQuery("SELECT COUNT(*) FROM loan")));
        System.out.println("insert\t" + outcome(() -> statement.executeUpdate("INSERT INTO loan VALUES (1)")));
        System.out.println("prepared update\t"
                + outcome(() -> connection.prepareStatement("UPDATE loan SET id = 2")));
        System.out.println("procedure\t" + outcome(() -> connection.prepareCall("CALL 1")));
        System.out.println("other thread's insert\t" + onAnotherThread());
    }

    private static String onAnotherThread() throws InterruptedException {
        final AtomicReference<String> result = new AtomicReference<>();
        final Thread other = new Thread(() -> result.set(outcome(() -> {
            try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:readonly");
                    Statement statement = connection.createStatement()) {
                return statement.executeUpdate("INSERT INTO loan VALUES (2)");
            }
        })));
        other.start();
        other.join();
        return result.get();
    }

    private static String outcome(final Sent sent) {
        try {
            sent.send();
            return "sent";
        } catch (ReadOnlyThreads.Blocked e) {
            return "blocked";
        } catch (SQLException e) {
            return "failed " + e.getErrorCode();
        }
    }

    // A statement sent, which may fail as JDBC does
    private interface Sent {
        Object send() throws SQLException;
    }
}
