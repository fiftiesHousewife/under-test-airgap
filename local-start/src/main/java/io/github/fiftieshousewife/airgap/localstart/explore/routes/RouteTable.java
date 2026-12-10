package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredPaths;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.explore.prerequisites.MakersFirst;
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
import lombok.Getter;

// The routes the explorer knows, once each by method, path and button, an API document's kept whole; which to try next
// (see priorityOf, Budget and waits); each try counted unless sent back to a start page; whether all are spent.
public final class RouteTable {

    private static final int FIRST = 10_000_000;
    private static final int WAITING = Integer.MIN_VALUE / 4;
    private final ExploreSettings settings;
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();
    private RegisteredPaths served = RegisteredPaths.none();
    private final Set<String> anyMethod = new HashSet<>();
    @Getter
    private final LostLogin login = new LostLogin();
    private final Budget budget;

    private RouteTable(final ExploreSettings settings, final MakersFirst makers) {
        this.settings = settings;
        this.budget = new Budget(settings, routes.values(), makers);
    }

    // The start pages, the routes each page names (see PageRoutes) and those registered; makers from an earlier map
    public static RouteTable seeded(final ExploreSettings settings, final List<Resource> pages, final File routes)
            throws IOException {
        final RouteTable table = new RouteTable(settings, MakersFirst.beside(routes));
        table.served = RegisteredPaths.in(routes, Urls.root(settings.getBase()));
        table.seed(pages);
        RegisteredRoute.read(routes, Urls.root(settings.getBase())).forEach(table::addRegistered);
        return table;
    }

    // A route registered for any method is sent as a GET only where no page names its path; a page's route for the path
    // found later takes the place of that GET while it is untried, since sending both can undo the page's, as a login's
    private void addRegistered(final RegisteredRoute registered) {
        final Route route = Requests.of(registered, settings.getValues().keySet());
        if (registered.isAnyMethod() && routes.values().stream().anyMatch(each -> Requests.isOnPathOf(each, route))) {
            return;
        }
        add(route);
        if (registered.isAnyMethod() && routes.containsKey(route.key())) {
            anyMethod.add(route.key());
        }
    }

    private void seed(final List<Resource> pages) throws IOException {
        for (final String start : settings.getStart()) {
            final URL url = Urls.resolve(settings.getBase(), start);
            starts.add(url.getPath());
            addKept(new Route("GET", url));
        }
        Requests.login(settings).ifPresent(this::addKept);
        final URL root = Urls.root(settings.getBase());
        for (final Resource page : pages) {
            PageRoutes.of(page, root).forEach(this::add);
        }
    }

    // The route to try next, of those ready (whose fields have values) first: see priorityOf
    public Route next(final Predicate<Route> ready) {
        final List<Route> untried = routes.values().stream()
                .filter(route -> route.isUntried() && !Words.destroys(route)).collect(Collectors.toList());
        final boolean readyLeft = untried.stream().anyMatch(ready);
        final Set<String> readFirst = budget.readFirst();
        return routes.values().stream().max(Comparator.comparingInt(route -> waits(route, ready, readyLeft)
                || budget.destroysLater(route, !untried.isEmpty(), readFirst) ? WAITING : priorityOf(route)))
                .orElseThrow(IllegalStateException::new);
    }

    // An untried route with no values for its fields waits while one that has them is untried, and a route waits for
    // the rows it found missing (see Budget#waitsForRows), each until no other route is left to try
    private boolean waits(final Route route, final Predicate<Route> ready, final boolean readyLeft) {
        return readyLeft && route.isUntried() && !ready.test(route) || budget.waitsForRows(route);
    }

    public Collection<Route> all() {
        return routes.values();
    }

    // First a linked form the settings hold values for, such as a login, then as the budget spends (see Budget)
    int priorityOf(final Route route) {
        final boolean given = route.getFields().keySet().stream().anyMatch(settings.getValues()::containsKey);
        final int spending = budget.priority(route);
        return spending == Budget.SPENT ? spending
                : spending + (given && route.isLinked() && route.getTries() == 0 ? FIRST : 0);
    }

    // A try, unless the request was sent back to a start page, such as the login, and what it made of the budget
    public void counted(final Route route, final Page page, final int found) {
        login.sent(route, page);
        if (isBounced(route, page.getUrl().getPath(), found)) {
            route.bounced();
        } else {
            route.tried(found, page.getStatus());
        }
        budget.counted(route, found);
    }

    private boolean isBounced(final Route route, final String ended, final int found) {
        return found == 0 && !ended.equals(route.getUrl().getPath()) && starts.contains(ended);
    }

    // Wakes each spent route whose queries found no row in a table a try has just written (see Budget)
    public void wrote(final Set<String> tables, final SqlFacts sql) {
        budget.wrote(tables, sql);
    }

    public boolean isSpent() {
        return budget.isAllSpent();
    }

    public void add(final Route route) {
        anyMethod.removeIf(key -> routes.get(key).isUntried() && Requests.isOnPathOf(routes.get(key), route)
                && routes.remove(key) != null);
        if (isWanted(route)) {
            routes.values().removeIf(each -> Requests.replaces(route, each));
            routes.merge(route.key(), route, Requests::preferred);
        }
    }

    private boolean isWanted(final Route route) {
        return settings.allows(route) && (!route.isLinked() || served.serves(route.getUrl().getPath()))
                && routes.values().stream().noneMatch(each -> Requests.replaces(each, route));
    }

    private void addKept(final Route route) {
        served.keep(route.getUrl().getPath());
        add(route);
    }
}
