package io.github.fiftieshousewife.airgap.testbench.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Map;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import org.junit.jupiter.api.Test;

// The explorer sends every method the JDK's HTTP client can, so not PATCH
class SentRoutesTest {

    @Test
    void sendsEveryMethodTheJdksClientCanButPatch() throws MalformedURLException {
        final ExploreSettings local = ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\"}"));
        final URL owners = URI.create("http://localhost:8080/owners/1").toURL();
        assertAll(
                () -> assertThat(SentRoutes.allows(local, Route.mapped("PUT", owners))).isTrue(),
                () -> assertThat(SentRoutes.allows(local, Route.mapped("PATCH", owners))).isFalse());
    }
}
