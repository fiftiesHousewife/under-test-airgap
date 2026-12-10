package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;

// A foundation run gathers the SQL the prerequisite map is made from, and little else: the creates and updates, each
// tried a few times at most, so their checks of the body pass and their lookups run; and each read of one row by an id
// in its path, whose lookup pairs its table with the create on the same path. It sends no delete, and no list
final class Foundation {

    static final int MOST_TRIES = 3;

    private Foundation() {
    }

    static boolean sends(final Route route) {
        final String method = route.getMethod();
        return "POST".equals(method) || "PUT".equals(method)
                || "GET".equals(method) && !Urls.unfilled(route.getUrl().getPath()).isEmpty();
    }
}
