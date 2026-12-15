package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.jdbc.TestData;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A table made while the explorer runs is kept as the statements that make it, and a test that met it replays them
// before it loads the table's rows: once, though the next test in the class meets it too
class SchemaChangesTest {

    @Test
    void keepsATableMadeAtRunTimeAndReplaysItBeforeItsRows(@TempDir final Path folder) throws Exception {
        madeWhileKept(folder);
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:notes_replayed");
                Statement statement = connection.createStatement()) {
            statement.execute("create table other (id integer)");
            for (int test = 0; test < 2; test++) {
                loadWith(folder.resolve("resources"), "notes_replayed/notes@1", "notes_replayed/~schema@1");
            }
            assertAll(
                    () -> assertThat(TableDataTest.logged(folder))
                            .filteredOn(line -> line.contains("notes_made/~schema")).hasSize(2).first().asString()
                            .contains("notes_made/~schema@0"),
                    () -> assertThat(bodies(statement)).isEqualTo("kept"));
        }
    }

    // A table made, written and read while the data is kept, then what was kept moved to be a test's resources
    private static void madeWhileKept(final Path folder) throws SQLException, IOException {
        TableDataTest.capturingInto(folder);
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:notes_made");
                Statement statement = connection.createStatement()) {
            statement.execute("create table notes (id integer primary key, body varchar(20))");
            statement.execute("insert into notes values (1, 'kept')");
            statement.executeQuery("select body from notes").close();
        }
        asResources(folder);
    }

    // What the explorer kept, as a generated test's resources, for another database
    private static void asResources(final Path folder) throws IOException {
        final Path resources = Files.createDirectories(folder.resolve("resources/airgap/data"));
        Files.move(folder.resolve("calls-data/notes_made"), resources.resolve("notes_replayed"));
        Files.move(resources.resolve("notes_replayed/notes/1.csv"), resources.resolve("notes_replayed/notes.csv"));
    }

    private static void loadWith(final Path resources, final String... data) throws Exception {
        final Thread thread = Thread.currentThread();
        final ClassLoader before = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(new URL[] {resources.toUri().toURL()}, before)) {
            thread.setContextClassLoader(loader);
            TestData.load(data);
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    private static String bodies(final Statement statement) throws SQLException, IOException {
        try (ResultSet rows = statement.executeQuery("select body from notes")) {
            return rows.next() ? rows.getString(1) : "";
        }
    }
}
