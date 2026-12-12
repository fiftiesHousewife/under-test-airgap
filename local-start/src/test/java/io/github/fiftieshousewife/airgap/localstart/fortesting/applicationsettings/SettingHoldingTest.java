package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.fortesting.Systems;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The settings holding a system's address are those it names, or else the keys of the application's Spring settings
// whose values hold one of its addresses, in properties files and YAML alike.
class SettingHoldingTest {

    private static final String ADDRESS = "jdbc:postgresql://db.example.invalid:5432/orders";

    @Test
    void findsTheKeysWhoseValuesHoldAnAddress() {
        final Resource properties = new Resource("application.properties",
                "# the database\nspring.datasource.url=${ORDERS_URL:" + ADDRESS + "}\nserver.port=8080\n");
        final Resource yaml = new Resource("BOOT-INF/classes/application-prod.yml",
                "spring:\n  datasource:\n    username: app\n  second:\n    url: \"" + ADDRESS + "\"\nother: x\n");
        assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect"), Arrays.asList(properties, yaml),
                Collections.<String, String>emptyMap()).keySet())
                .containsExactly("spring.datasource.url", "spring.second.url");
    }

    @Test
    void takesTheSettingsASystemNames() {
        final Resource properties = new Resource("application.properties", "other.url=" + ADDRESS + "\n");
        assertAll(
                () -> assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect", "orders.url"),
                        Collections.singletonList(properties), Collections.<String, String>emptyMap()).keySet())
                        .containsExactly("orders.url"),
                () -> assertThat(Arrays.asList("application.yaml", "config/application-local.properties",
                        "myapplication.properties", "application.properties.bak", "application-.yml"))
                        .filteredOn(SettingHolding::isSpringSettings)
                        .containsExactly("application.yaml", "config/application-local.properties"));
    }

    @Test
    void readsAValueAsTheStartSawItFromItsEnvironmentAndTakesASettingHoldingOnlyTheHost() {
        final Resource properties = new Resource("application.properties", "spring.datasource.hikari.jdbcUrl="
                + "${DB_URL:jdbc:postgresql://localhost:5432/orders}\ntenant.host=${DB_HOST:localhost}\n"
                + "tenant.name=${DB_NAME:orders}\nother.host=db.example.invalid.elsewhere\n");
        final Map<String, String> environment = new HashMap<>();
        environment.put("DB_URL", ADDRESS);
        environment.put("DB_HOST", "db.example.invalid");
        assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect"),
                Collections.singletonList(properties), environment))
                .containsExactly(entry("spring.datasource.hikari.jdbcUrl", ADDRESS),
                        entry("tenant.host", "db.example.invalid"));
    }

    // A production deployment's way: the address only in an environment variable, which Spring reads as the setting
    // its name gives, SPRING_DATASOURCE_URL as spring.datasource.url
    @Test
    void takesAnEnvironmentVariableHoldingAnAddressAsTheSettingSpringReadsItAsWhenNoFileHoldsIt() {
        final Map<String, String> environment = new HashMap<>();
        environment.put("SPRING_DATASOURCE_URL", ADDRESS);
        environment.put("HOME", "/home/app");
        assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect"), Collections.singletonList(
                new Resource("application.properties", "server.port=8080\n")), environment))
                .containsExactly(entry("spring.datasource.url", ADDRESS));
    }
}
