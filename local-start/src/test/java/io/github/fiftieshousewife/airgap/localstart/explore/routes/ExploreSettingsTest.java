package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.SchemaKeys;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The explorer explores only an application on this machine; with no settings it doesn't explore, and what it
// isn't told has defaults: start at /, at most 400 requests, stop after 80 that find nothing; it always avoids logging
// out and a picture check, besides what the project names.
// Every explore setting the reader accepts is in the schema and named in the guide, and the schema has no other
class ExploreSettingsTest {
    private static ExploreSettings of(final String json) {
        return ExploreSettings.of((Map<?, ?>) JsonText.parse(json));
    }

    @Test
    void exploresOnlyThisMachineAndHasDefaults() {
        final ExploreSettings local = of("{\"base\": \"http://localhost:8080\", \"avoid\": [\"delete\"]}");
        assertAll(
                () -> assertThat(ExploreSettings.of(Collections.emptyMap())).isNull(),
                () -> assertThat(local.getStart()).containsExactly("/"),
                () -> assertThat(local.getAvoid()).containsExactly("logout", "exit", "captcha", "kaptcha",
                        "validatecode", "verifycode", "delete"),
                () -> assertThat(local.mostRequests(30)).isEqualTo(300),
                () -> assertThat(local.getPatiencePerRoute()).isEqualTo(3),
                () -> assertThatThrownBy(() -> of("{\"base\": \"http://localhost\", \"requests\": 300}"))
                        .hasMessageContaining("requests_per_route"),
                () -> assertThatThrownBy(() -> of("{\"base\": \"http://shop.example.com\"}"))
                        .hasMessageContaining("on this machine"),
                () -> assertThatThrownBy(() -> of("{\"base\": \"https://localhost:8443\"}"))
                        .hasMessageContaining("an http address"),
                () -> assertThatThrownBy(() -> of("{\"base\": \"http://localhost\", \"depth\": 3}"))
                        .hasMessageContaining("depth"));
    }

    @Test
    void sendsEveryMethodTheJdksClientCanButPatch() throws MalformedURLException {
        final ExploreSettings local = of("{\"base\": \"http://localhost:8080\"}");
        final URL owners = URI.create("http://localhost:8080/owners/1").toURL();
        assertAll(
                () -> assertThat(local.allows(Route.mapped("PUT", owners))).isTrue(),
                () -> assertThat(local.allows(Route.mapped("PATCH", owners))).isFalse());
    }

    @Test
    void matchTheSchemaAndTheGuide() {
        assertAll(
                () -> assertThat(SchemaKeys.at("properties", "explore")).isEqualTo(
                        SchemaKeys.sorted(ExploreSettings.KEYS)),
                () -> assertThat(SchemaKeys.notInTheGuide(ExploreSettings.KEYS)).isEmpty());
    }
}
