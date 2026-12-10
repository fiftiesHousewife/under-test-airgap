package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A route with no 2xx whose value reached a query that found no row, in a table in which none has been seen, waits:
// other routes go first, so its tries are kept for once a create makes the row; with no other left, it goes
class RowWaitsTest {

    private static Route posted(final String path, final String field) throws IOException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        route.addField(field, "");
        return route;
    }

    @Test
    void sendsOtherRoutesBeforeOneWaitingForRowsAndItOnceNoneIsLeft() throws IOException {
        final RouteTable routes = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": []}")), Collections.emptyList(), null);
        final Route loans = posted("/loans", "clientId");
        final Route clients = posted("/clients", "name");
        routes.add(loans);
        routes.add(clients);
        routes.counted(loans, new Page(loans.getUrl(), 404, ""), 1);
        final Route progressingFirst = routes.next(route -> true);
        routes.wrote(Collections.emptySet(), SqlFactsForTests.lacking("POST /loans", "client"));
        final Route whileWaiting = routes.next(route -> true);
        routes.all().remove(clients);
        assertAll(
                () -> assertThat(progressingFirst).isSameAs(loans),
                () -> assertThat(whileWaiting).isSameAs(clients),
                () -> assertThat(routes.next(route -> true)).isSameAs(loans));
    }
}
