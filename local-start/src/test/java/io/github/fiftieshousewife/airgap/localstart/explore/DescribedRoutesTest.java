package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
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
    void sendsTheDocumentsOperationWhereTheHandlersWasFoundFirst() throws IOException {
        assertThat(onlyRoute(false, true).getOperation().isDescribed()).isTrue();
    }

    @Test
    void keepsTheDocumentsOperationWhereTheHandlersIsFoundAfter() throws IOException {
        assertThat(onlyRoute(true, false).getOperation().isDescribed()).isTrue();
    }

    private static Route onlyRoute(final boolean firstDescribed, final boolean thenDescribed) throws IOException {
        final Operation operation = ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0);
        final RouteTable table = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": [\"/\"]}")), Collections.emptyList(), null);
        table.add(Requests.of(operation.toBuilder().described(firstDescribed).build(), Collections.emptySet()));
        table.add(Requests.of(operation.toBuilder().described(thenDescribed).build(), Collections.emptySet()));
        return table.all().stream().filter(route -> "POST /moves".equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
    }
}
