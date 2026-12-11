package io.github.fiftieshousewife.airgap.localstart.explore.repeats;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * The response each request got, by its route and values, kept so a request sent again with the same values while no
 * request has written to the database since is answered from here, not sent: the application would respond the same,
 * and a slow route would cost its time again. A request that wrote makes every request worth sending again.
 */
public final class Repeats {

    private final Map<String, Map.Entry<Page, Integer>> responses = new HashMap<>();
    private int writes;

    /**
     * @param routes the routes, each counted a try when answered from here
     * @param candidates the values to choose from
     * @param chosen the next route to try, chosen from the routes
     * @return the next route and the values to send it; a request the same as one this kept a response for, with
     *     nothing written since, is counted as a try with that response and the next is chosen; none once every route
     *     is spent
     */
    public Optional<Map.Entry<Route, Map<String, String>>> next(final RouteTable routes, final Candidates candidates,
            final Supplier<Route> chosen) {
        while (!routes.isSpent()) {
            final Route route = chosen.get();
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
        final Map.Entry<Page, Integer> before = responses.get(key(route, values));
        return before != null && before.getValue() == writes ? Optional.of(before.getKey()) : Optional.empty();
    }

    /**
     * @param route the route sent, by its key
     * @param values the values sent
     * @param page the response
     * @return the response
     */
    public Page kept(final String route, final Map<String, String> values, final Page page) {
        responses.put(key(route, values), new AbstractMap.SimpleImmutableEntry<>(page, writes));
        return page;
    }

    /** @param wrote whether the last request sent wrote to the database */
    public void wrote(final boolean wrote) {
        writes += wrote ? 1 : 0;
    }

    private static String key(final String route, final Map<String, String> values) {
        return route + "\n" + new TreeMap<>(values);
    }
}
