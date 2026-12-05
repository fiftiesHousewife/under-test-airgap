package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.Collections;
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
        assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect"), Arrays.asList(properties, yaml)))
                .containsExactly("spring.datasource.url", "spring.second.url");
    }

    @Test
    void takesTheSettingsASystemNames() {
        final Resource properties = new Resource("application.properties", "other.url=" + ADDRESS + "\n");
        assertAll(
                () -> assertThat(SettingHolding.of(Systems.database("orders", "h2-in-dialect", "orders.url"),
                        Collections.singletonList(properties))).containsExactly("orders.url"),
                () -> assertThat(Arrays.asList("application.yaml", "config/application-local.properties",
                        "myapplication.properties", "application.properties.bak", "application-.yml"))
                        .filteredOn(SettingHolding::isSpringSettings)
                        .containsExactly("application.yaml", "config/application-local.properties"));
    }
}
