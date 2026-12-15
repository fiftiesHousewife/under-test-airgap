package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** The explorer's route of each create, and the fields the document lists that a create's tries found it rejects. */
public final class CreatedRoutes {

    private final Supplier<Collection<Route>> routes;

    /** @param routes the explorer's routes as they stand, among them every create in the API document */
    public CreatedRoutes(final Supplier<Collection<Route>> routes) {
        this.routes = routes;
    }

    /**
     * @param key the create, as METHOD /path
     * @return its route
     * @throws IOException if the explorer has no route for it
     */
    public Route of(final String key) throws IOException {
        return routes.get().stream()
                .filter(route -> route.getOperation() != null && route.getOperation().key().equals(key)).findFirst()
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT,
                        "airgap: the create %s is in the API document but not among the explorer's routes", key)));
    }

    /**
     * Keeps, on the route of each create that made a row, each field a failure said the application doesn't take and
     * the 2xx was sent without, as a field the document lists that the application rejects.
     *
     * @param ended how each create ended, by its key
     * @return the same ends
     * @throws IOException if the explorer has no route for a create
     */
    public Map<String, Next> withRejections(final Map<String, Next> ended) throws IOException {
        for (final Map.Entry<String, Next> each : ended.entrySet()) {
            if (each.getValue().getStep() == Next.Step.SUCCEEDED && !each.getValue().getNotTaken().isEmpty()) {
                final Route route = of(each.getKey());
                each.getValue().getNotTaken().forEach(field -> rejected(route, field));
            }
        }
        return ended;
    }

    private static void rejected(final Route route, final NotTaken field) {
        route.getCheck().rejected(new AbstractMap.SimpleImmutableEntry<>(Collections.singletonList(field.getField()),
                Collections.<String>emptyList()), field.getValue() == null ? Collections.<String, String>emptyMap()
                : Collections.singletonMap(field.getField(), field.getValue()), field.getMessage());
    }
}
