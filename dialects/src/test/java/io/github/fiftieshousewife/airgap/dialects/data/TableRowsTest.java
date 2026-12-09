package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Two saves of a table never run at once: a request's and a background job's would each keep the same new rows as
// versions of their own
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "A save throws what H2 throws")
class TableRowsTest {

    private static final String URL = "jdbc:h2:mem:table_rows_saved;DB_CLOSE_DELAY=-1";

    private final ExecutorService threads = Executors.newFixedThreadPool(2);

    @AfterEach
    void stopThreads() {
        threads.shutdownNow();
    }

    @Test
    void savesOneTableAtATime(@TempDir final Path folder) throws Exception {
        try (Connection first = DriverManager.getConnection(URL); Connection second = DriverManager.getConnection(URL);
                Statement statement = first.createStatement()) {
            statement.execute("create table jobs (id integer primary key, name varchar(9))");
            statement.execute("insert into jobs values (1, 'mail')");
            final CountDownLatch saving = new CountDownLatch(1);
            final CountDownLatch release = new CountDownLatch(1);
            final AtomicBoolean secondStarted = new AtomicBoolean();
            final Future<String> held = saved(new Held(first, saving, release), folder);
            awaited(saving);
            final Future<String> after = saved(new Noted(second, secondStarted), folder);
            Thread.sleep(300);
            final boolean startedWhileHeld = secondStarted.get();
            release.countDown();
            assertAll(
                    () -> assertThat(startedWhileHeld).as("the second save started during the first").isFalse(),
                    () -> assertThat(held.get(10, TimeUnit.SECONDS)).isEqualTo("saved/jobs@1"),
                    () -> assertThat(after.get(10, TimeUnit.SECONDS)).isEqualTo("saved/jobs@1"));
        }
    }

    private static void awaited(final CountDownLatch latch) throws InterruptedException {
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("airgap: a save never reached the point the test waits for");
        }
    }

    private Future<String> saved(final Database database, final Path folder) {
        return threads.submit(() -> new TableRows(database, "jobs").write(folder.toFile(), "saved"));
    }

    // H2 itself, through a connection
    @SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "SQL_INJECTION_JDBC"},
            justification = "The test's own statements, run on H2 in memory")
    private static class Direct implements Database {

        private final Connection connection;

        Direct(final Connection connection) {
            this.connection = connection;
        }

        @Override
        public List<String[]> rows(final String sql, final int columns, final String... parameters) throws Exception {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int each = 0; each < parameters.length; each++) {
                    statement.setString(each + 1, parameters[each]);
                }
                final List<String[]> rows = new ArrayList<>();
                try (ResultSet found = statement.executeQuery()) {
                    while (found.next()) {
                        final String[] row = new String[columns];
                        for (int column = 0; column < columns; column++) {
                            row[column] = found.getString(column + 1);
                        }
                        rows.add(row);
                    }
                }
                return rows;
            }
        }

        @Override
        public void run(final String sql) throws Exception {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    // A save that waits, once it has begun, until it is released
    private static final class Held extends Direct {

        private final CountDownLatch saving;
        private final CountDownLatch release;

        Held(final Connection connection, final CountDownLatch saving, final CountDownLatch release) {
            super(connection);
            this.saving = saving;
            this.release = release;
        }

        @Override
        public void run(final String sql) throws Exception {
            saving.countDown();
            awaited(release);
            super.run(sql);
        }
    }

    // A save that notes when it begins
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Database throws what H2 throws")
    private static final class Noted extends Direct {

        private final AtomicBoolean started;

        Noted(final Connection connection, final AtomicBoolean started) {
            super(connection);
            this.started = started;
        }

        @Override
        public List<String[]> rows(final String sql, final int columns, final String... parameters) throws Exception {
            started.set(true);
            return super.rows(sql, columns, parameters);
        }
    }
}
