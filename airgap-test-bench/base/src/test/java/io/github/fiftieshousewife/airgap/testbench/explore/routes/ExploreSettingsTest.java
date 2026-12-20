package io.github.fiftieshousewife.airgap.testbench.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.settings.SchemaKeys;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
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
    void matchTheSchemaAndTheGuide() {
        assertAll(
                () -> assertThat(SchemaKeys.at("properties", "explore")).isEqualTo(
                        SchemaKeys.sorted(ExploreSettings.KEYS)),
                () -> assertThat(SchemaKeys.notInTheGuide(ExploreSettings.KEYS)).isEmpty());
    }

    @Test
    @DisplayName("The routes the settings name are sent by method and path ending; with none named, every route is")
    void sendsTheNamedRoutesOnly() {
        final ExploreSettings named = of("{\"base\": \"http://localhost:8080\", \"routes\": [\"POST /loans\"]}");
        assertAll(
                () -> assertThat(named.sends("POST /api/v1/loans")).isTrue(),
                () -> assertThat(named.sends("GET /api/v1/loans")).isFalse(),
                () -> assertThat(named.sends("POST /api/v1/clients")).isFalse(),
                () -> assertThat(of("{\"base\": \"http://localhost:8080\"}").sends("POST /api/v1/clients")).isTrue());
    }

    @Test
    @DisplayName("Chosen bodies are off unless the settings turn them on")
    void choosesBodiesOnlyWhenAsked() {
        assertAll(
                () -> assertThat(of("{\"base\": \"http://localhost:8080\"}").isChosenBodies()).isFalse(),
                () -> assertThat(of("{\"base\": \"http://localhost:8080\", \"chosen_bodies\": true}")
                        .isChosenBodies()).isTrue());
    }
}
