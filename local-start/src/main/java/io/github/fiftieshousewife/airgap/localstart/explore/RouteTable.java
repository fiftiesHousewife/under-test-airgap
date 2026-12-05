package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// The routes the explorer knows, each once by its method, path and button, the fields of each sighting merged; which to
// try next; and each try counted, unless the request was sent back to a start page, with the run of tries that found
// nothing new. Next is first a form the settings give values for, such as a login; then the route that has just found
// a new statement before one tried as often that found none. A route that deletes waits until every other has been
// tried, so it doesn't destroy what their pages show; a link whose fields no page has shown a value for yet waits
// until those that have values have been, so a page that needs a row's name gets the one a list page shows.
final class RouteTable {

    private static final int FIRST = 1_000;
    private static final int MOST_BOUNCES = 3;
    private static final int WAITING = Integer.MIN_VALUE / 4;
    private final ExploreSettings settings;
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();
    private int triesFindingNothing;

    private RouteTable(final ExploreSettings settings) {
        this.settings = settings;
    }

    // The start pages; and each of the application's own pages at its own address, every route it names, read as from
    // its root, and each address a descriptor maps (see Explorer.addressesOf), so a page nothing links to is reached
    // routes: the file of routes the agent kept as the application registered them, or null for none
    static RouteTable seeded(final ExploreSettings settings, final List<Resource> pages, final File routes)
            throws IOException {
        final RouteTable table = new RouteTable(settings);
        table.seed(pages);
        for (final RegisteredRoute registered : RegisteredRoute.read(routes, Urls.resolve(settings.getBase(), "/"))) {
            final Route route = new Route(registered.getMethod(), registered.getUrl());
            registered.getFields().forEach(route::addField);
            table.add(route);
        }
        return table;
    }

    private void seed(final List<Resource> pages) throws IOException {
        for (final String start : settings.getStart()) {
            final URL url = Urls.resolve(settings.getBase(), start);
            starts.add(url.getPath());
            add(new Route("GET", url));
        }
        final URL root = Urls.resolve(settings.getBase(), "/");
        for (final Resource page : pages) {
            PageReader.routes(new Page(root, 0, page.getText())).forEach(this::add);
            for (final String address : Explorer.addressesOf(page)) {
                add(Route.mapped(Urls.resolve(root, address)));
            }
        }
    }

    // The route to try next, of those ready (whose fields have values) first: see priority
    Route next(final Predicate<Route> ready) {
        final Set<Route> destroying = routes.values().stream().filter(Words::destroys).collect(Collectors.toSet());
        final List<Route> untried = routes.values().stream()
                .filter(route -> route.isUntried() && !destroying.contains(route)).collect(Collectors.toList());
        final boolean readyLeft = untried.stream().anyMatch(ready);
        return routes.values().stream().max(Comparator.comparingInt(route -> waits(route, ready, readyLeft)
                || destroying.contains(route) && !untried.isEmpty() ? WAITING : priority(route)))
                .orElseThrow(IllegalStateException::new);
    }

    // An untried route with no values yet for its fields waits while one that has them is untried
    private static boolean waits(final Route route, final Predicate<Route> ready, final boolean readyLeft) {
        return readyLeft && route.isUntried() && !ready.test(route);
    }

    Collection<Route> all() {
        return routes.values();
    }

    // First a form the settings give values for, such as a login, so what is behind it is reached; then by the route's
    // own. Before that, a route that deletes, removes or the like waits until every other has been tried, so it doesn't
    // destroy what their pages show, and one whose fields have no values yet until those that have them have been
    private int priority(final Route route) {
        final boolean given = route.getFields().keySet().stream().anyMatch(settings.getValues()::containsKey);
        return own(route) + (given && route.getTries() == 0 ? FIRST : 0);
    }

    // Higher first: a route that found new statements is tried again before one tried as often that found none, and one
    // sent back to a start page after those not yet tried; one with no fields, every try of which is the same, is tried
    // once, and one sent back again and again no more
    private static int own(final Route route) {
        if (route.getBounces() >= MOST_BOUNCES || route.getFields().isEmpty() && route.getTries() > 0) {
            return Integer.MIN_VALUE / 2;
        }
        return route.getFound() * 3 - route.getTries() - route.getBounces();
    }

    // A try, unless the request was sent back to a start page, such as the login, from another; and the run of tries
    // that found nothing new, a route's first not counted, so every route is tried before the run ends the exploring
    void counted(final Route route, final Page page, final int found) {
        final boolean untried = route.isUntried();
        final String ended = page.getUrl().getPath();
        if (isBounced(route, ended, found)) {
            route.bounced();
        } else {
            route.tried(found, page.getStatus());
        }
        triesFindingNothing = found > 0 ? 0 : triesFindingNothing + (untried ? 0 : 1);
    }

    private boolean isBounced(final Route route, final String ended, final int found) {
        return found == 0 && !ended.equals(route.getUrl().getPath()) && starts.contains(ended);
    }

    int triesInARowFindingNothing() {
        return triesFindingNothing;
    }

    void add(final Route route) {
        if (settings.allows(route)) {
            routes.merge(route.key(), route, (kept, other) -> {
                kept.merge(other);
                return kept;
            });
        }
    }
}
