package io.github.fiftieshousewife.airgap.localstart.explore.repeats;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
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
 * that can change with no write, as a lost session's 401 or 403, a timeout's 408, a 429 or a server error, isn't kept.
 */
public final class Repeats {

    private static final Set<Integer> PASSING = new HashSet<>(Arrays.asList(0, 401, 403, 408, 429));
    private static final int SERVER_ERROR = 500;

    private final Map<String, Page> responses = new HashMap<>();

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
        while (!routes.isSpent()) {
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

    /**
     * @param route the route, by its key
     * @param values the values it is to be sent
     * @return the response the same request got, if nothing was written since; empty if it should be sent
     */
    public Optional<Page> unchanged(final String route, final Map<String, String> values) {
        return Optional.ofNullable(responses.get(key(route, values)));
    }

    /**
     * @param route the route sent, by its key
     * @param values the values sent
     * @param page the response
     * @return the response
     */
    public Page kept(final String route, final Map<String, String> values, final Page page) {
        if (page.getStatus() < SERVER_ERROR && !PASSING.contains(page.getStatus())) {
            responses.put(key(route, values), page);
        }
        return page;
    }

    /** @param wrote whether the last request sent wrote to the database */
    public void wrote(final boolean wrote) {
        if (wrote) {
            responses.clear();
        }
    }

    private static String key(final String route, final Map<String, String> values) {
        return route + "\n" + new TreeMap<>(values);
    }
}
