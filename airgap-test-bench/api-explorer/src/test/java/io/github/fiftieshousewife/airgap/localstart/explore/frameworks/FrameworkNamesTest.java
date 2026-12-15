package io.github.fiftieshousewife.airgap.localstart.explore.frameworks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.AbstractMap;
import org.junit.jupiter.api.Test;

// Each framework listing's names, under the variable of the path that takes one, from the shapes Actuator and
// springdoc document; nothing from another path, or a body that isn't JSON
class FrameworkNamesTest {

    @Test
    void readsTheNamesEachListingHoldsUnderAnyBasePath() {
        assertAll(
                () -> assertThat(FrameworkNames.in("/management/caches", "{\"cacheManagers\":{\"cacheManager\":"
                        + "{\"caches\":{\"users\":{\"target\":\"x\"},\"labels\":{\"target\":\"y\"}}}}}"))
                        .containsExactly(
                                new AbstractMap.SimpleImmutableEntry<>("cache", "users"),
                                new AbstractMap.SimpleImmutableEntry<>("cache", "labels")),
                () -> assertThat(FrameworkNames.in("/actuator/env", "{\"propertySources\":[{\"name\":\"server.ports\","
                        + "\"properties\":{\"local.server.port\":{\"value\":8080}}}]}")).containsExactly(
                                new AbstractMap.SimpleImmutableEntry<>("toMatch", "local.server.port")),
                () -> assertThat(FrameworkNames.in("/management/configprops", "{\"contexts\":{\"app\":{\"beans\":"
                        + "{\"spring.datasource-x\":{\"prefix\":\"spring.datasource\"}}}}}")).containsExactly(
                                new AbstractMap.SimpleImmutableEntry<>("prefix", "spring.datasource")),
                () -> assertThat(FrameworkNames.in("/v3/api-docs/swagger-config", "{\"urls\":[{\"url\":"
                        + "\"/v3/api-docs/admin\",\"name\":\"admin\"}]}")).containsExactly(
                                new AbstractMap.SimpleImmutableEntry<>("group", "admin")),
                () -> assertThat(FrameworkNames.in("/api/caches", "<html></html>")).isEmpty(),
                () -> assertThat(FrameworkNames.in("/api/owners", "{\"cacheManagers\":{}}")).isEmpty());
    }
}
