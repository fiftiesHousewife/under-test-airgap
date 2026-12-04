package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.io.IOException;
import java.net.URL;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

// The routes the explorer knows, each once by its method, path and button, the fields of each sighting merged; which to
// try next; and each try counted, unless the request was sent back to a start page.
final class RouteTable {

    private static final int FIRST = 1_000;
    private Predicate<Route> allowed = route -> false;
    private Map<String, String> known = Collections.emptyMap();
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();

    // The start pages, and every route the application's own pages name, read as from its root
    void seed(final ExploreSettings settings, final List<Resource> pages) throws IOException {
        allowed = settings::allows;
        known = settings.getValues();
        routes.clear();
        for (final String start : settings.getStart()) {
            final URL url = new URL(settings.getBase(), start);
            starts.add(url.getPath());
            add(new Route("GET", url));
        }
        for (final Resource page : pages) {
            PageReader.routes(new Page(new URL(settings.getBase(), "/"), 0, page.getText())).forEach(this::add);
        }
    }

    Route next() {
        return routes.values().stream().max(Comparator.comparingInt(this::priority))
                .orElseThrow(IllegalStateException::new);
    }

    Collection<Route> all() {
        return routes.values();
    }

    // First a form the settings give values for, such as a login, so what is behind it is reached; then by the route's
    // own
    private int priority(final Route route) {
        final boolean given = route.getFields().keySet().stream().anyMatch(known::containsKey);
        return route.priority() + (given && route.getTries() == 0 ? FIRST : 0);
    }

    // A try, unless the request was sent back to a start page, such as the login, from another
    void counted(final Route route, final Page page, final int found) {
        final String ended = page.getUrl().getPath();
        final boolean back = !ended.equals(route.getUrl().getPath()) && starts.contains(ended);
        if (back && found == 0) {
            route.bounced();
        } else {
            route.tried(found, page.getStatus());
        }
    }

    void add(final Route route) {
        if (allowed.test(route)) {
            routes.merge(route.key(), route, (kept, other) -> {
                kept.merge(other);
                return kept;
            });
        }
    }
}
