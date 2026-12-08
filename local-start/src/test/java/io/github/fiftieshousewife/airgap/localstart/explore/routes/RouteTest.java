package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.URI;
import org.junit.jupiter.api.Test;

// A field first sent alone starts the route's round of tries again; the same field again doesn't, or a field an
// application rejects each time it is sent alone would keep the round at its start.
class RouteTest {

    @Test
    void startsItsRoundAgainOnlyForAFieldNewlySentAlone() throws IOException {
        final Route route = new Route("POST", URI.create("http://localhost:8080/api/products").toURL());
        route.addField("legacyMapping", "");
        route.addField("name", "");
        route.tried(0, 400);
        route.sendAlone("legacyMapping");
        final int afterFirst = route.roundTries();
        route.tried(0, 400);
        route.sendAlone("legacyMapping");
        assertAll(
                () -> assertThat(afterFirst).isZero(),
                () -> assertThat(route.roundTries()).isEqualTo(1),
                () -> assertThat(route.isOptional("legacyMapping")).isTrue());
    }
}
