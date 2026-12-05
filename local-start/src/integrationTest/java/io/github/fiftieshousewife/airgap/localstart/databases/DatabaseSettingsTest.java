package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.StandIn;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// What the loop decides about a system's Postgres server before and without starting it: its database, the user and
// password it writes, and that a host setting and a port setting come as a pair.
class DatabaseSettingsTest {

    private static final String SETTINGS = DatabaseServersTest.SETTINGS;

    private static DatabaseServers start(final Path folder, final String settings)
            throws IOException, InterruptedException {
        return DatabaseServers.start(LocalStartSettings.parse(settings, folder.toFile()), ServerLaunch.builder()
                .java("java").libraries(ServerLibraries.none()).folder(folder.toFile()).build());
    }

    // The user and password are written beside each address setting, a system's own also winning
    @Test
    void writesTheUserAndPasswordBesideEachAddressSettingTheSystemsOwnWinning(@TempDir final Path folder)
            throws IOException {
        final DatabaseServers servers = new DatabaseServers(Collections.singletonMap("fineract-db",
                new ServerAccess("jdbc:postgresql://localhost:15432/fineract_tenants", "airgap", "pw")),
                Collections.<ExternalSystem, PostgresProcess>emptyMap(), null);
        final Map<String, StandIn> written = new StandIns(LocalStartSettings.parse(SETTINGS.replace(
                "\"databases\"", "\"also\": {\"fineract.tenant.username\": \"app\"}, \"databases\""),
                folder.toFile()), StandInServers.none(), servers).firstPass();
        assertAll(
                () -> assertThat(written.get("spring.datasource.hikari.username").getValue()).isEqualTo("airgap"),
                () -> assertThat(written.get("spring.datasource.hikari.password").getValue()).isEqualTo("pw"),
                () -> assertThat(written.get("fineract.tenant.username").getValue()).isEqualTo("app"),
                () -> assertThat(written.get("fineract.tenant.password").getValue()).isEqualTo("pw"),
                () -> assertThat(written.get("fineract.tenant.port").getValue()).isEqualTo("15432"),
                () -> assertThat(written.get("spring.datasource.hikari.jdbcUrl").getValue()).doesNotContain("pw"),
                () -> assertThat(servers.loginSettings("nobody", Collections.singletonList("a.url"))).isEmpty(),
                () -> assertThat(new ServerAccess("jdbc:x", "u", "secret").toString()).doesNotContain("secret"));
    }

    // A host setting moved to this machine with production's port could reach a tunnel to production
    @Test
    void needsAHostAndPortSettingAsAPair(@TempDir final Path folder) {
        final String hostOnly = SETTINGS.replace(", \"fineract.tenant.port\"", "");
        final String portOnly = SETTINGS.replace(", \"fineract.tenant.host\"", "");
        assertAll(
                () -> assertThatThrownBy(() -> start(folder, hostOnly)).isInstanceOf(IOException.class)
                        .hasMessageContaining("system 'fineract-db' lists a host setting but no port setting"),
                () -> assertThatThrownBy(() -> start(folder, portOnly)).isInstanceOf(IOException.class)
                        .hasMessageContaining("lists a port setting but no host setting"),
                () -> PostgresSystems.checkPairs(LocalStartSettings.parse(SETTINGS, folder.toFile()).getSystems()),
                () -> PostgresSystems.checkPairs(LocalStartSettings.parse(SETTINGS.replace("local-postgres-server",
                        "in-process-server").replace(", \"fineract.tenant.port\"", ""), folder.toFile())
                        .getSystems()));
    }

    @Test
    void choosesTheDatabaseFromTheJdbcAddressThenTheListThenTheId() {
        final ExternalSystem plain = ExternalSystem.builder().id("orders")
                .addresses(Collections.singletonList("db.example.invalid:5432")).build();
        final ExternalSystem listed = ExternalSystem.builder().id("orders")
                .addresses(Collections.singletonList("db.example.invalid:5432"))
                .databases(Arrays.asList("ledger", "audit")).build();
        final ExternalSystem named = ExternalSystem.builder().id("orders").addresses(Collections.singletonList(
                "jdbc:postgresql://db.example.invalid:5432/orders_live?ssl=true")).build();
        assertAll(
                () -> assertThat(PostgresSystems.databaseOf(plain)).isEqualTo("orders"),
                () -> assertThat(PostgresSystems.databaseOf(listed)).isEqualTo("ledger"),
                () -> assertThat(PostgresSystems.databaseOf(named)).isEqualTo("orders_live"),
                () -> assertThat(PostgresSystems.toMake("ledger", Arrays.asList("ledger", "postgres", "audit")))
                        .containsExactly("ledger", "audit"));
    }
}
