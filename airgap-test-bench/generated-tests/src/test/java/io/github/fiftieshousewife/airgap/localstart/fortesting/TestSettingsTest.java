package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A database H2 stands in for in its dialect gets airgap's driver and its kept schema; one in-process keeps local
// start's value; a system kept refused, or with no setting, gets a row instead, and one the application under test
// would reach, a row saying no tests are written.
class TestSettingsTest {

    private static TestSettings inLoopsFolder(final Path root) {
        return TestSettings.builder().fixtures(Fixtures.of(root.toFile(), null))
                .folder(new File(root.toFile(), "build/loop")).build();
    }

    @Test
    void givesEachDatabaseItsStandIn(@TempDir final Path root) throws IOException {
        TextFiles.write(new File(root.toFile(), "testing/airgap-schemas/orders.sql"), "create table t (id int);");
        final TestSettings settings = TestSettings.builder().fixtures(Fixtures.of(root.toFile(), null))
                .inProcess((system, names) -> Collections.singletonMap(names.get(0), "jdbc:h2:mem:" + system.getId()))
                .build()
                .add(Systems.database("orders", "h2-in-dialect"), Collections.singletonMap("spring.datasource.url", ""))
                .add(Systems.database("audit", "in-process-server"), Collections.singletonMap("audit.url", ""))
                .add(Systems.database("billing", "keep-refused"), Collections.singletonMap("billing.url", ""))
                .add(Systems.database("stock", "h2-in-dialect"), Collections.<String, String>emptyMap());
        final Map<String, String[]> each = settings.settings();
        assertAll(
                () -> assertThat(each.get("spring.datasource.url")[0]).isEqualTo("jdbc:airgap:postgresql:orders"),
                () -> assertThat(each.get("airgap.changelog.orders")).isEqualTo(each.get("spring.datasource.url")),
                () -> assertThat(each.get("spring.datasource.driver-class-name")[0]).isEqualTo(DriverSettings.DRIVER),
                () -> assertThat(each.get("spring.jpa.hibernate.ddl-auto")[0]).isEqualTo("none"),
                () -> assertThat(each.get("audit.url")[0]).isEqualTo("jdbc:h2:mem:audit"),
                () -> assertThat(each).doesNotContainKey("billing.url"),
                () -> assertThat(settings.rows()).hasSize(3).anyMatch(row -> row.contains("billing is kept refused"))
                        .anyMatch(row -> row.contains("stock: no setting")));
    }

    @Test
    void writesNoTestsWhenTheApplicationWouldReachASystemNotKeptRefused(@TempDir final Path root)
            throws IOException {
        final TestSettings settings = inLoopsFolder(root)
                .add(Systems.database("billing", "keep-refused"), Collections.singletonMap("billing.url", ""))
                .add(Systems.database("orders", "local-postgres-server"), Collections.singletonMap("orders.url", ""));
        assertAll(
                () -> assertThat(settings.standsInForAll()).isFalse(),
                () -> assertThat(settings.rows()).hasSize(3)
                        .contains("[-] no tests written: the application under test would reach orders"));
    }

    @Test
    void namesTheSystemsProcedureStubsAsAFixtureOnTheClassPath(@TempDir final Path root) throws IOException {
        TextFiles.write(new File(root.toFile(), "testing/airgap-procedures/orders/total.json"),
                "{\"procedure\": \"orders.total\", \"parameters\": [{\"name\": \"total\", \"direction\": \"out\"}],"
                        + " \"cases\": [{\"out\": {\"total\": 15.5}, \"status\": 0, \"answers\": []}]}");
        final TestSettings settings = inLoopsFolder(root)
                .add(Systems.database("orders", "h2-in-dialect"), Collections.singletonMap("orders.url", ""));
        assertAll(
                () -> assertThat(settings.settings().get("orders.url")[0])
                        .isEqualTo("jdbc:airgap:postgresql:orders;stubs=classpath:airgap/orders/stubs.txt"),
                () -> assertThat(settings.files()).containsOnlyKeys("resources/airgap/orders/stubs.txt"));
    }

    @Test
    void givesADatabaseWhoseAddressIsBuiltInCodeTheStandInsOwnHostAndTheAgentsRedirects(@TempDir final Path root)
            throws IOException {
        final TestSettings settings = inLoopsFolder(root).add(Systems.database("orders", "h2-in-dialect"), held());
        assertAll(
                () -> assertThat(settings.settings().get("spring.datasource.hikari.jdbcUrl")[0])
                        .isEqualTo("jdbc:postgresql://orders.airgap.invalid:5432/tenants"),
                () -> assertThat(settings.settings().get("tenant.host")[0]).isEqualTo("orders.airgap.invalid"),
                () -> assertThat(settings.settings()).doesNotContainKey("spring.datasource.hikari.driverClassName"),
                () -> assertThat(settings.files()).containsEntry("resources/airgap-jdbc-redirects.txt",
                        "orders.airgap.invalid 5432 postgresql\n"));
    }

    @Test
    void sendsEveryConnectionToTheDatabaseItsChangelogMakesWhenTheAddressIsBuiltInCode(@TempDir final Path root)
            throws IOException {
        TextFiles.write(new File(root.toFile(), "testing/airgap-schemas/orders.sql"), "create table t (id int);");
        final TestSettings settings = inLoopsFolder(root).add(Systems.database("orders", "h2-in-dialect"), held());
        assertThat(settings.files()).containsEntry("resources/airgap-jdbc-redirects.txt",
                "orders.airgap.invalid 5432 postgresql database=orders\n");
    }

    private static Map<String, String> held() {
        final Map<String, String> held = new LinkedHashMap<>();
        held.put("spring.datasource.hikari.jdbcUrl", "jdbc:postgresql://db.example.invalid:5432/tenants");
        held.put("tenant.host", "db.example.invalid");
        return held;
    }
}
