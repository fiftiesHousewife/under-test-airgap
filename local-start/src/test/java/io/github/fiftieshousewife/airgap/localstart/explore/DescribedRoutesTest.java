package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A route an API document describes takes the place of the same route known only from its handler's fields, whichever
// is found first, since only the document holds each field's type
class DescribedRoutesTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.1\", \"paths\": {\"/moves\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"properties\": {\"bookingId\": {\"type\": \"integer\"}}}}}}}}}}";

    @Test
    void sendsTheDocumentsRouteWhereTheHandlersWasFoundFirst() throws IOException {
        assertThat(onlyRoute(false).getFields()).containsOnlyKeys("bookingId");
    }

    @Test
    void keepsTheDocumentsRouteWholeWhereTheHandlersIsFoundAfter() throws IOException {
        assertThat(onlyRoute(true).getFields()).containsOnlyKeys("bookingId");
    }

    @Test
    void sendsTheDocumentsRouteInPlaceOfTheHandlersForAPathItsTemplateMatches() throws IOException {
        final URL base = Urls.of("http://localhost:8080/");
        final RouteTable table = table();
        table.add(Requests.of(ApiDocument.operations(DOCUMENT.replace("/moves", "/moves/1"), base).get(0).toBuilder()
                .described(false).build(), Collections.emptySet()));
        table.add(Requests.of(ApiDocument.operations(DOCUMENT.replace("/moves", "/moves/{moveId}"), base).get(0),
                Collections.emptySet()));
        assertThat(table.all()).extracting(Route::key).containsExactly("GET /start", "POST /moves/%7BmoveId%7D");
    }

    // The document's route holds bookingId; the handler's, made without the document's types, holds notes
    private static Route onlyRoute(final boolean documentFirst) throws IOException {
        final URL base = Urls.of("http://localhost:8080/");
        final Route document = Requests.of(ApiDocument.operations(DOCUMENT, base).get(0), Collections.emptySet());
        final Route handlers = Requests.of(ApiDocument.operations(DOCUMENT.replace("bookingId", "notes"), base).get(0)
                .toBuilder().described(false).build(), Collections.emptySet());
        final RouteTable table = table();
        table.add(documentFirst ? document : handlers);
        table.add(documentFirst ? handlers : document);
        return table.all().stream().filter(route -> "POST /moves".equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    // A table that starts with only the start page, which the tests leave out
    private static RouteTable table() throws IOException {
        final RouteTable table = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": [\"/start\"]}")), Collections.emptyList(), null);
        return table;
    }
}
