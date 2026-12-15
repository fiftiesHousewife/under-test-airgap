package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A table the explorer wrote with SQL is written out as the stand-in writes one out: its rows in the data folder and a
// line naming its state in the stand-in's log, marked as the explorer's; nothing before the data folder is made
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An in-memory H2 database of the test's own, with H2's own user")
class WrittenOutTest {

    // The agent's list of the databases it serves, naming the one the connection reaches shop
    private static void served(final Path folder, final Connection connection) throws IOException, SQLException {
        Files.writeString(folder.resolve("calls-h2-servers.jsonl"), String.format(Locale.ROOT,
                "{\"database\":\"jdbc:h2:mem:shop;MODE=PostgreSQL\",\"url\":\"%s\"}%n",
                connection.getMetaData().getURL()), StandardCharsets.UTF_8);
    }

    private static Connection withAnOrder(final String database) throws SQLException {
        final Connection connection = DriverManager.getConnection("jdbc:h2:mem:" + database + ";DB_CLOSE_DELAY=-1",
                "sa", "");
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE orders (id INT PRIMARY KEY, customer VARCHAR(20))");
            statement.execute("INSERT INTO orders VALUES (1, 'ada')");
        }
        return connection;
    }

    @Test
    void writesOutTheTablesRowsAndNamesItsStateInTheExplorersLog(@TempDir final Path folder)
            throws IOException, SQLException {
        Files.createDirectories(folder.resolve("calls-data"));
        try (Connection connection = withAnOrder("writtenout")) {
            served(folder, connection);
            new WrittenOut(connection, folder.resolve("calls-sql.jsonl").toFile()).table("ORDERS");
        }
        final String logged = Files.readString(folder.resolve("calls-data.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(logged).startsWith("{\"table\":\"orders\",\"data\":\"shop/orders@1")
                        .endsWith(",\"by\":\"explorer\"}\n"),
                () -> assertThat(folder.resolve("calls-data/shop/orders/1.csv")).content().contains("\"ada\""));
    }

    @Test
    void writesNothingOutBeforeTheDataFolderIsMade(@TempDir final Path folder) throws IOException, SQLException {
        try (Connection connection = withAnOrder("unwritten")) {
            served(folder, connection);
            new WrittenOut(connection, folder.resolve("calls-sql.jsonl").toFile()).table("orders");
        }
        assertThat(folder.resolve("calls-data.jsonl")).doesNotExist();
    }
}
