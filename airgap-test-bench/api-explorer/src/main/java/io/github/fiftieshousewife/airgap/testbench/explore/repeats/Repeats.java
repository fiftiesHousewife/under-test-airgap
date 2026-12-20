package io.github.fiftieshousewife.airgap.testbench.explore.repeats;

import io.github.fiftieshousewife.airgap.testbench.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.RouteTable;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * The response each request got, by its route and values, kept so a request sent again with the same values while no
 * request has written to the database since is answered from here, not sent: the application would respond the same,
 * and a slow route would cost its time again. A request that wrote makes every request worth sending again. A response
 * that can change with no write, as a timeout's 408, a 429 or a server error, isn't kept. Nor is a 401 or 403 the
 * first time, as a lost session gives one: only once the same request gets the same one again, as a rule of the
 * application's does.
 */
public final class Repeats {

    private static final Set<Integer> PASSING = new HashSet<>(Arrays.asList(0, 408, 429));
    private static final Set<Integer> BLOCKED = new HashSet<>(Arrays.asList(401, 403));
    private static final int SERVER_ERROR = 500;

    private final Map<String, Page> responses = new HashMap<>();
    private final Map<String, String> blockedOnce = new HashMap<>();

    /**
     * @param routes the routes, each counted a try when answered from here
     * @param candidates the values to choose from
     * @param chosen the next route to try, chosen from the routes; none if none is left to try
     * @return the next route and the values to send it; a request the same as one this kept a response for, with
     *     nothing written since, is counted as a try with that response and the next is chosen; none once every route
     *     is spent
     */
    public Optional<Map.Entry<Route, Map<String, String>>> next(final RouteTable routes, final Candidates candidates,
            final Supplier<Optional<Route>> chosen) {
        while (!routes.getBudget().isAllSpent()) {
            final Optional<Route> next = chosen.get();
            if (!next.isPresent()) {
                return Optional.empty();
            }
            final Route route = next.get();
            final Map<String, String> values = candidates.forTry(route);
            final Optional<Page> before = unchanged(route.key(), values);
            if (!before.isPresent()) {
                return Optional.of(new AbstractMap.SimpleImmutableEntry<>(route, values));
            }
            routes.counted(route, before.get(), candidates.correctionsIn(route, before.get(), values));
        }
        return Optional.empty();
    }

    // Takes route, the route, by its key; and values, the values it is to be sent. Returns the response the same
    // request got, if nothing was written since; empty if it should be sent.
    Optional<Page> unchanged(final String route, final Map<String, String> values) {
        return Optional.ofNullable(responses.get(key(route, values)));
    }

    /**
     * @param route the route sent, by its key
     * @param values the values sent
     * @param page the response
     * @return the response
     */
    public Page kept(final String route, final Map<String, String> values, final Page page) {
        final String key = key(route, values);
        if (isKept(key, page)) {
            responses.put(key, page);
        }
        return page;
    }

    /**
     * Keeps the response a route got with values changed before it was sent, such as its path field given a fresh row,
     * under the values chosen too, so a repeat chosen with them is found.
     *
     * @param route the route sent, by its key
     * @param chosen the values chosen for it
     * @param sent the values it was sent
     */
    public void keptAs(final String route, final Map<String, String> chosen, final Map<String, String> sent) {
        Optional.ofNullable(responses.get(key(route, sent))).ifPresent(page -> responses.put(key(route, chosen), page));
    }

    private boolean isKept(final String key, final Page page) {
        if (BLOCKED.contains(page.getStatus())) {
            return page.getBody().equals(blockedOnce.put(key, page.getBody()));
        }
        return page.getStatus() < SERVER_ERROR && !PASSING.contains(page.getStatus());
    }

    /** @param wrote whether the last request sent wrote to the database */
    public void wrote(final boolean wrote) {
        if (wrote) {
            responses.clear();
            blockedOnce.clear();
        }
    }

    private static String key(final String route, final Map<String, String> values) {
        return route + "\n" + new TreeMap<>(values);
    }
}
