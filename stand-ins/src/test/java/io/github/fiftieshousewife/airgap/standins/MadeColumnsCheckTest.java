package io.github.fiftieshousewife.airgap.standins;

import static io.github.fiftieshousewife.airgap.standins.TableLoadingTest.started;
import static io.github.fiftieshousewife.airgap.standins.TableLoadingTest.withResources;
import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.jdbc.TestData;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A table checked after a request, its state's columns naming ~made, leaves out the keys, dates and times a test's run
// makes afresh, and still finds a row missing; a table of keys alone is checked by its rows' count
class MadeColumnsCheckTest {

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Starting the stand-in throws what H2 throws")
    private static Path movedTo(final Path folder, final String database) throws Exception {
        Files.move(started(folder).resolve("airgap/data/clients_checked"), folder.resolve("airgap/data/" + database));
        return folder;
    }

    @Test
    void leavesOutTheKeysDatesAndTimesATestsRunMakes(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_made");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date,"
                    + " paid numeric(9, 2))");
            statement.execute("insert into clients values (17, 'Bea', date '2026-12-09', 1.5), (18, null, null, null)");
            assertThat(withResources(movedTo(folder, "clients_made"),
                    () -> TestData.differing("clients_made/clients@2-3;~made"))).isEmpty();
        }
    }

    @Test
    void findsARowMissingWithTheMadeColumnsLeftOut(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_unmade");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date,"
                    + " paid numeric(9, 2))");
            statement.execute("insert into clients values (18, null, null, null)");
            assertThat(withResources(movedTo(folder, "clients_unmade"),
                    () -> TestData.differing("clients_unmade/clients@2-3;~made"))).containsExactly(
                            "clients_unmade/clients: 0 rows the explorer didn't meet, 1 row it met missing");
        }
    }

    @Test
    void countsTheRowsOfATableOfKeysAlone(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:links_counted");
                Statement statement = connection.createStatement()) {
            statement.execute("create table links (client_id integer, office_id integer,"
                    + " primary key (client_id, office_id))");
            statement.execute("insert into links values (17, 4)");
            final Path tables = Files.createDirectories(folder.resolve("airgap/data/links_counted"));
            Files.write(tables.resolve("links.csv"), ("\"AIRGAP_ROW\",\"client_id\",\"office_id\"\n"
                    + "\"1\",\"7\",\"4\"\n\"2\",\"8\",\"4\"\n").getBytes(StandardCharsets.UTF_8));
            assertThat(withResources(folder, () -> TestData.differing("links_counted/links@1-2;~made")))
                    .containsExactly("links_counted/links: 0 rows the explorer didn't meet, 1 row it met missing");
        }
    }
}
