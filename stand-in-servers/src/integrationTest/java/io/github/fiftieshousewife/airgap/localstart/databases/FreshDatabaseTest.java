package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.StandIn;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Before each start, a real Postgres's database is made fresh: what the last start wrote is gone, and the schema the
// project keeps is made again, its rows with it, so every start begins on the same data, as H2 in memory does. A schema
// Postgres refuses stops the loop with Postgres's reason.
// Each test starts a real Postgres, which needs shared memory an AI assistant's sandbox blocks.
@SuppressFBWarnings(value = "SQL_INJECTION_JDBC", justification = "The SQL is the test's own")
@Tag("no-sandbox")
class FreshDatabaseTest {

    private static final String KEPT = "create table owners (id integer primary key, name varchar(80));\n"
            + "insert into owners values (1, 'kept');\n";

    private static DatabaseServers start(final Path folder, final String schema) throws IOException,
            InterruptedException {
        final Path keptFolder = Files.createDirectories(folder.resolve(SchemaFiles.KEPT));
        Files.write(keptFolder.resolve("billing-db.sql"), schema.getBytes(StandardCharsets.UTF_8));
        return DatabaseServers.start(LocalStartSettings.parse(DatabaseServersTest.SETTINGS, folder.toFile()),
                ServerLaunch.builder().java(System.getProperty("java.home") + File.separator + "bin" + File.separator
                        + "java").libraries(DatabaseServersTest.TEST_CLASS_PATH).folder(folder.toFile())
                        .schemas(new SchemaFiles(folder.toFile(), folder.toFile())).build());
    }

    // Runs the SQL as the application would, and returns the first column of the first row, if it asks for one
    private static String asTheApplication(final DatabaseServers servers, final Path folder, final String sql)
            throws IOException, SQLException {
        final Map<String, StandIn> login = new StandIns(LocalStartSettings.parse(DatabaseServersTest.SETTINGS,
                folder.toFile()), StandInServers.none(), servers).firstPass();
        try (Connection connection = DriverManager.getConnection(servers.address("billing-db"),
                login.get("spring.datasource.hikari.username").getValue(),
                login.get("spring.datasource.hikari.password").getValue());
                Statement statement = connection.createStatement()) {
            if (!statement.execute(sql)) {
                return "";
            }
            try (ResultSet rows = statement.getResultSet()) {
                return rows.next() ? rows.getString(1) : "";
            }
        }
    }

    @Test
    void beginsEachStartOnTheKeptSchemaAndRows(@TempDir final Path folder)
            throws IOException, InterruptedException, SQLException {
        try (DatabaseServers servers = start(folder, KEPT)) {
            servers.fresh();
            asTheApplication(servers, folder, "insert into owners values (2, 'a start wrote this')");
            final String during = asTheApplication(servers, folder, "select count(*) from owners");
            servers.fresh();
            assertAll(
                    () -> assertThat(during).isEqualTo("2"),
                    () -> assertThat(asTheApplication(servers, folder, "select string_agg(name, ',') from owners"))
                            .isEqualTo("kept"));
        }
    }

    @Test
    void stopsWithPostgressReasonForASchemaItRefuses(@TempDir final Path folder)
            throws IOException, InterruptedException, SQLException {
        try (DatabaseServers servers = start(folder, "create table owners (id number(10));")) {
            assertThatThrownBy(servers::fresh).isInstanceOf(IOException.class)
                    .hasMessageContaining("didn't run on the local Postgres").hasMessageContaining("number");
        }
    }

    @Test
    void makesItEmptyWhenNoSchemaIsKept(@TempDir final Path folder)
            throws IOException, InterruptedException, SQLException {
        try (DatabaseServers servers = start(folder, KEPT)) {
            servers.fresh();
            Files.delete(folder.resolve(SchemaFiles.KEPT).resolve("billing-db.sql"));
            servers.fresh();
            assertThat(asTheApplication(servers, folder,
                    "select count(*) from information_schema.tables where table_schema = 'public'"))
                    .isEqualTo(String.valueOf(Collections.emptyList().size()));
        }
    }
}
