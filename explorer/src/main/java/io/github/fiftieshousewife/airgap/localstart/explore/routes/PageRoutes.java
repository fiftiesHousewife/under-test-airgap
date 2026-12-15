package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.web.ServedPages;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The routes the application's pages name: each address a page is served at, or a descriptor maps (see
// ServedPages.addressesOf), and the routes its text links to. The application's own page, a template a controller may
// render anywhere, is read from the root; a library's only if it is served, from where it is served: its links go to
// its own pages, such as a time-zone list's to the time zones beside it, never to the application's.
final class PageRoutes {

    private PageRoutes() {
    }

    static List<Route> of(final Resource page, final URL root) throws IOException {
        final List<String> addresses = ServedPages.addressesOf(page);
        final List<Route> routes = new ArrayList<>();
        for (final String address : addresses) {
            routes.add(Route.mapped("GET", Urls.under(root, address)));
        }
        routes.addAll(linked(page, addresses, root));
        return routes;
    }

    private static List<Route> linked(final Resource page, final List<String> addresses, final URL root)
            throws IOException {
        if (!page.isFromALibrary()) {
            return PageReader.routes(new Page(root, 0, page.getText()));
        }
        return addresses.isEmpty() ? Collections.<Route>emptyList()
                : PageReader.routes(new Page(Urls.under(root, addresses.get(0)), 0, page.getText()));
    }
}
