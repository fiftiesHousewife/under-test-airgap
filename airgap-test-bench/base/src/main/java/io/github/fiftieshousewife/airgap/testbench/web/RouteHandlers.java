package io.github.fiftieshousewife.airgap.testbench.web;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The method each route runs, as the routes file the agent wrote holds it ({@code a.b.C.name}), by the route's method
 * and path. The file holds a path's variables given the value 1, so a route the API document names with its variables
 * in braces is found with each given 1. {@code NONE} holds no route's handler.
 */
public final class RouteHandlers {

    public static final RouteHandlers NONE = new RouteHandlers(Collections.emptyMap());

    private static final Pattern VARIABLE = Pattern.compile("\\{[^}]*}");

    private final Map<String, String> byRoute;

    private RouteHandlers(final Map<String, String> byRoute) {
        this.byRoute = byRoute;
    }

    /**
     * @param routes the routes the routes file lists
     * @return each one's handler, where the agent kept one
     */
    public static RouteHandlers of(final Collection<RegisteredRoute> routes) {
        final Map<String, String> handlers = new HashMap<>();
        for (final RegisteredRoute route : routes) {
            if (!route.getHandler().isEmpty()) {
                handlers.put(key(route.getMethod(), route.getUrl().getPath()), route.getHandler());
            }
        }
        return new RouteHandlers(handlers);
    }

    /**
     * @param route the route as the API document's operation names it, {@code POST /clients/{clientId}/notes}
     * @return the handler it runs, if the routes file holds it
     */
    public Optional<String> of(final String route) {
        final String[] parts = route.split(" ", 2);
        return parts.length < 2 ? Optional.empty()
                : Optional.ofNullable(byRoute.get(key(parts[0], VARIABLE.matcher(parts[1]).replaceAll("1"))));
    }

    /**
     * @return whether no route's handler is known
     */
    public boolean isEmpty() {
        return byRoute.isEmpty();
    }

    private static String key(final String method, final String path) {
        return String.format(Locale.ROOT, "%s %s", method.toUpperCase(Locale.ROOT), path);
    }
}
