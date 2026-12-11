package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

// A route whose path holds a part in braces that nothing fills, as a link written as a template, is taken out of the
// table and told to the console, and the next route is tried in its place
class UnfilledTest {

    private static Progress keptIn(final List<String> told) {
        return new Progress() {
            @Override
            public void row(final String text) {
                told.add(text);
            }
        };
    }

    @Test
    void passesOverARouteWhosePathPartNothingFills() throws IOException {
        final RouteTable routes = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": [\"/\"]}")), Collections.emptyList(), null);
        final Route start = routes.all().iterator().next();
        routes.counted(start, new Page(Urls.of("http://localhost:8080/"), 200, ""), 0);
        routes.add(Route.mapped("GET", Urls.of("http://localhost:8080/clients/%7BclientId%7D")));
        routes.add(Route.mapped("GET", Urls.of("http://localhost:8080/clients")));
        final List<String> told = new ArrayList<>();
        final Route next = new Unfilled(routes, keptIn(told)).next(route -> true).orElseThrow(AssertionError::new);
        assertAll(
                () -> assertThat(next.key()).isEqualTo("GET /clients"),
                () -> assertThat(routes.all().stream().map(Route::key).collect(Collectors.toList()))
                        .containsExactly("GET /", "GET /clients"),
                () -> assertThat(told).containsExactly(
                        "[!] explore: skipped GET /clients/{clientId}, with no value for its path's clientId"));
    }

    @Test
    void choosesNoneWhenEveryRouteLeftIsSpent() throws IOException {
        final RouteTable routes = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": [\"/\"]}")), Collections.emptyList(), null);
        final Route start = routes.all().iterator().next();
        IntStream.range(0, 30).forEach(each -> routes.counted(start, new Page(start.getUrl(), 404, ""), 0));
        routes.add(Route.mapped("GET", Urls.of("http://localhost:8080/clients/%7BclientId%7D")));
        assertThat(new Unfilled(routes, keptIn(new ArrayList<>())).next(route -> true)).isEmpty();
    }
}
