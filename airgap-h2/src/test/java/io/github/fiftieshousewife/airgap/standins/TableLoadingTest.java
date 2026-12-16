package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.jdbc.TestData;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A test loads a state of a table in place of its rows, the versions it names from the table's file, its ids as they
// were, its next id past them; a state of no versions empties the table, with no file. A table is checked against a
// state, its rows and the state's compared with the table's column types.
class TableLoadingTest {

    @Test
    void loadsATableInPlaceOfItsRowsWithItsIds(@TempDir final Path folder) throws Exception {
        final Path tables = Files.createDirectories(folder.resolve("airgap/data/clients_loaded"));
        Files.write(tables.resolve("clients.csv"), ("\"AIRGAP_ROW\",\"id\",\"name\"\n\"1\",\"5\",\"Old\"\n"
                + "\"2\",\"7\",\"Bea\"\n").getBytes(StandardCharsets.UTF_8));
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_loaded");
                Statement statement = connection.createStatement()) {
            TableDataTest.clientsWithAnn(statement);
            loadWith(folder, "clients_loaded/clients@2");
            statement.execute("insert into clients (name) values ('Cy')");
            assertThat(names(statement)).isEqualTo("7 Bea, 8 Cy");
        }
    }

    @Test
    void loadsATableMetEmptyWithNoFile(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_emptied");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9))");
            statement.execute("insert into clients values (1, 'Ann')");
            loadWith(folder, "clients_emptied/clients@");
            assertThat(names(statement)).isEmpty();
        }
    }

    @Test
    void findsATableHoldingTheStateItStartedIn(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_checked");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date,"
                    + " paid numeric(9, 2))");
            statement.execute("insert into clients values (7, 'Bea', date '2020-01-02', 1.5), (8, null, null, null)");
            assertThat(withResources(started(folder), () -> TestData.differing("clients_checked/clients@2-3")))
                    .isEmpty();
        }
    }

    @Test
    void namesEachTableNotHoldingTheStateItStartedIn(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_differing");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date,"
                    + " paid numeric(9, 2))");
            statement.execute("create table offices (id integer primary key)");
            statement.execute("insert into clients values (7, 'Bea', date '2020-01-02', 1.5), (9, 'Di', null, 0)");
            statement.execute("insert into offices values (1)");
            Files.move(started(folder).resolve("airgap/data/clients_checked"),
                    folder.resolve("airgap/data/clients_differing"));
            assertThat(withResources(folder, () -> TestData.differing("clients_differing/clients@2-3",
                    "clients_differing/offices@"))).containsExactly(
                            "clients_differing/clients: 1 row the explorer didn't meet, 1 row it met missing",
                            "clients_differing/offices: 1 row the explorer didn't meet, 0 rows it met missing");
        }
    }

    @Test
    void leavesOutTheColumnsSetAtEachStart(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_restarted");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date,"
                    + " paid numeric(9, 2))");
            statement.execute("insert into clients values (7, 'Bea', date '2026-12-08', 1.5), (8, null, null, null)");
            Files.move(started(folder).resolve("airgap/data/clients_checked"),
                    folder.resolve("airgap/data/clients_restarted"));
            assertThat(withResources(folder, () -> TestData.differing("clients_restarted/clients@2-3;BORN,other")))
                    .isEmpty();
        }
    }

    @Test
    void namesTheOneColumnThatMakesTheRowsDiffer(@TempDir final Path folder) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:clients_redated");
                Statement statement = connection.createStatement()) {
            statement.execute("create table clients (id integer primary key, name varchar(9), born date)");
            statement.execute("insert into clients values (7, 'Bea', date '2026-12-08'), (8, null, null)");
            Files.move(started(folder).resolve("airgap/data/clients_checked"),
                    folder.resolve("airgap/data/clients_redated"));
            assertThat(withResources(folder, () -> TestData.differing("clients_redated/clients@2-3"))).containsExactly(
                    "clients_redated/clients: 1 row the explorer didn't meet, 1 row it met missing,"
                            + " differing in \"born\"");
        }
    }

    // Versions of the clients' rows: Old, then Bea paid 1.50, then one of nulls
    static Path started(final Path folder) throws IOException {
        final Path tables = Files.createDirectories(folder.resolve("airgap/data/clients_checked"));
        Files.write(tables.resolve("clients.csv"), ("\"AIRGAP_ROW\",\"id\",\"name\",\"born\",\"paid\"\n"
                + "\"1\",\"5\",\"Old\",,\n\"2\",\"7\",\"Bea\",\"2020-01-02\",\"1.50\"\n\"3\",\"8\",,,\n")
                .getBytes(StandardCharsets.UTF_8));
        return folder;
    }

    private static void loadWith(final Path folder, final String data) throws Exception {
        withResources(folder, () -> {
            TestData.load(data);
            return null;
        });
    }

    static <T> T withResources(final Path folder, final Callable<T> work) throws Exception {
        final Thread thread = Thread.currentThread();
        final ClassLoader before = thread.getContextClassLoader();
        try (URLClassLoader resources = new URLClassLoader(new URL[] {folder.toUri().toURL()}, before)) {
            thread.setContextClassLoader(resources);
            return work.call();
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    private static String names(final Statement statement) throws SQLException {
        final StringBuilder names = new StringBuilder();
        try (ResultSet rows = statement.executeQuery("select id, name from clients order by id")) {
            while (rows.next()) {
                names.append(names.length() == 0 ? "" : ", ").append(rows.getInt(1)).append(' ')
                        .append(rows.getString(2));
            }
        }
        return names.toString();
    }
}
