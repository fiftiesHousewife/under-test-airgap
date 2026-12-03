package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.StandIn;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A system whose approach is local-postgres-server gets a real Postgres on this machine, from Zonky's embedded
// Postgres, with its databases made, for the loop's length: as Fineract needs, whose tenants' database is named in a
// JDBC URL and whose default tenant's database is found by a host and port setting. The application gets a user of
// its own, with a password, which isn't a superuser, and the superuser can't connect at all. The servers run on the
// jars of the test's own class path the loop was built with, which are Zonky and the binaries for this machine, as a
// build would fetch them. The tests that start a real Postgres need shared memory, which some sandboxes refuse.
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "DMI_CONSTANT_DB_PASSWORD", "SQL_INJECTION_JDBC"},
        justification = "Trying the superuser as Postgres makes it, with no password, and a wrong password; the SQL is"
                + " the test's own")
class DatabaseServersTest {

    static final String SETTINGS = "{\"systems\": [{\"id\": \"fineract-db\", \"addresses\": "
            + "[\"db.prd.example.invalid:5432\", \"jdbc:postgresql://db.prd.example.invalid:5432/fineract_tenants\"],"
            + " \"approach\": \"local-postgres-server\", \"settings\": [\"spring.datasource.hikari.jdbcUrl\","
            + " \"fineract.tenant.host\", \"fineract.tenant.port\"], \"databases\": [\"fineract_default\"]}]}";

    private static final ServerLibraries TEST_CLASS_PATH = (coordinates, leftOut) -> {
        final Properties built = new Properties();
        try (InputStream in = PostgresLibraries.class.getResourceAsStream(PostgresLibraries.CHECKSUMS)) {
            built.load(in);
        }
        return Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(File::new)
                .filter(jar -> built.containsKey(jar.getName())).collect(Collectors.toList());
    };

    private static DatabaseServers start(final Path folder) throws IOException, InterruptedException {
        return DatabaseServers.start(LocalStartSettings.parse(SETTINGS, folder.toFile()), ServerLaunch.builder()
                .java(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java")
                .libraries(TEST_CLASS_PATH).folder(folder.toFile()).build());
    }

    private static Map<String, StandIn> written(final Path folder, final DatabaseServers servers) throws IOException {
        return new StandIns(LocalStartSettings.parse(SETTINGS, folder.toFile()), StandInServers.none(), servers)
                .firstPass();
    }

    private static List<String> databases(final String address, final String user, final String password)
            throws SQLException {
        final List<String> names = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(address, user, password);
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("select datname from pg_database")) {
            while (rows.next()) {
                names.add(rows.getString(1));
            }
        }
        return names;
    }

    private static void run(final String address, final Map<String, StandIn> login, final String sql)
            throws SQLException {
        try (Connection connection = DriverManager.getConnection(address,
                login.get("spring.datasource.hikari.username").getValue(),
                login.get("spring.datasource.hikari.password").getValue());
                Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Test
    void startsARealPostgresWithItsDatabases(@TempDir final Path folder) throws IOException, InterruptedException {
        try (DatabaseServers servers = start(folder)) {
            final String address = servers.address("fineract-db");
            final Map<String, StandIn> written = written(folder, servers);
            final String user = written.get("spring.datasource.hikari.username").getValue();
            final String password = written.get("spring.datasource.hikari.password").getValue();
            assertAll(
                    () -> assertThat(address).matches("jdbc:postgresql://localhost:[0-9]+/fineract_tenants")
                            .doesNotContain(password),
                    () -> assertThat(user).isEqualTo(PostgresServer.USER),
                    () -> assertThat(password).matches("[A-Za-z0-9]{32}"),
                    () -> assertThat(written.get("fineract.tenant.username").getValue()).isEqualTo(user),
                    () -> assertThat(written.get("fineract.tenant.password").getValue()).isEqualTo(password),
                    () -> assertThat(databases(address, user, password)).contains("fineract_tenants",
                            "fineract_default"),
                    () -> assertThat(servers.ports()).hasSize(1));
        }
    }

    @Test
    void pointsEachSettingAtIt(@TempDir final Path folder) throws IOException, InterruptedException {
        try (DatabaseServers servers = start(folder)) {
            final String address = servers.address("fineract-db");
            final Map<String, StandIn> written = written(folder, servers);
            assertAll(
                    () -> assertThat(written.get("spring.datasource.hikari.jdbcUrl").getValue()).isEqualTo(address),
                    () -> assertThat(written.get("fineract.tenant.host").getValue()).isEqualTo("localhost"),
                    () -> assertThat(address).contains(":" + written.get("fineract.tenant.port").getValue() + "/"),
                    () -> assertThat(servers.address("nobody")).isNull());
        }
    }

    @Test
    void givesTheApplicationNoSuperuserAndLetsNobodyElseIn(@TempDir final Path folder)
            throws IOException, InterruptedException {
        try (DatabaseServers servers = start(folder)) {
            final Map<String, StandIn> written = written(folder, servers);
            final String address = servers.address("fineract-db");
            assertAll(
                    () -> assertThatThrownBy(() -> databases(address, "postgres", ""))
                            .isInstanceOf(SQLException.class),
                    () -> assertThatThrownBy(() -> databases(address, PostgresServer.USER, "wrong"))
                            .isInstanceOf(SQLException.class),
                    () -> assertThatThrownBy(() -> run(address, written,
                            "copy (select 1) to program 'echo planted'")).isInstanceOf(SQLException.class),
                    () -> assertThatThrownBy(() -> run(address, written, "create role other superuser"))
                            .isInstanceOf(SQLException.class));
        }
    }

    @Test
    void stopsWhenTheLoopEnds(@TempDir final Path folder) throws IOException, InterruptedException {
        final String address;
        final Map<String, StandIn> written;
        try (DatabaseServers servers = start(folder)) {
            address = servers.address("fineract-db");
            written = written(folder, servers);
        }
        assertThatThrownBy(() -> run(address, written, "select 1")).isInstanceOf(SQLException.class);
    }
}
