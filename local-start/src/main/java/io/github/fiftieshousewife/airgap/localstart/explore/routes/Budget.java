package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.prerequisites.MakersFirst;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// How the explorer spends its requests. A route with no 2xx yet whose last try made progress (a new statement or a new
// correction) goes first, so a create being corrected gets its 2xx before the routes that need what it makes; then each
// route not yet tried; then routes with no 2xx yet; last, routes with a 2xx, for more SQL. A route is spent once it
// makes no progress for a round of its fields and the settings' patience. A spent route with no 2xx is woken when
// another route gets its first 2xx, a few times at most, and when one writes a table in which its queries found no row,
// once for each table, as the request may have made the row it lacked. A route sent back to a start page again and
// again, or tried 200 times (three in a foundation run), is spent for good, as is one with no fields once tried, every
// try of which is the same. The exploring ends when every route is spent. Before all of these, a create an earlier
// run's prerequisite map names as a maker (see MakersFirst) with no 2xx yet, once the makers it needs are done, for two
// rounds of its fields, so the rows other routes wait on are made first.
final class Budget {

    static final int SPENT = Integer.MIN_VALUE / 2;
    static final int MOST_FOUNDATION_TRIES = 3;
    private static final int STEP = 1_000_000;
    private static final int MOST_BOUNCES = 3;
    private static final int MOST_TRIES = 200;
    private static final int MOST_WAKES = 3;
    private final int patience;
    private final int mostTries;
    private final Collection<Route> all;
    private final Map<String, Integer> from = new HashMap<>();
    private final Map<String, Integer> wakes = new HashMap<>();
    private final Set<String> progressing = new HashSet<>();
    private final Set<String> wokenFor = new HashSet<>();
    private final MakersFirst makers;
    private Map<String, Route> byKey = Collections.emptyMap();
    private int indexed = -1;

    Budget(final ExploreSettings settings, final Collection<Route> all, final MakersFirst makers) {
        this.patience = settings.getPatiencePerRoute();
        this.mostTries = settings.isFoundation() ? MOST_FOUNDATION_TRIES : MOST_TRIES;
        this.all = all;
        this.makers = makers;
    }

    // Notes a try: progress if it found something; a route's first 2xx wakes the spent routes
    void counted(final Route route, final int found, final boolean firstAnswer) {
        if (found > 0) {
            progressing.add(route.key());
            from.put(route.key(), route.getTries());
        } else {
            progressing.remove(route.key());
        }
        if (firstAnswer) {
            all.stream().filter(each -> each.getAnswered() == 0 && isSpent(each)).forEach(this::wake);
        }
    }

    // Wakes each spent route with no 2xx whose queries found no row in one of the tables a try has just written, once
    // for each such table, however often it was woken before: the row it lacked may be there now
    void wrote(final Set<String> tables, final Function<String, Set<String>> foundEmpty) {
        if (!tables.isEmpty()) {
            all.stream().filter(each -> each.getAnswered() == 0 && isSpent(each)).forEach(each -> {
                final Set<String> lacked = new HashSet<>(foundEmpty.apply(each.key()));
                lacked.retainAll(tables);
                if (lacked.stream().anyMatch(table -> wokenFor.add(each.key() + " " + table))) {
                    from.put(each.key(), each.getTries());
                }
            });
        }
    }

    private void wake(final Route route) {
        if (wakes.merge(route.key(), 1, Integer::sum) <= MOST_WAKES) {
            from.put(route.key(), route.getTries());
        }
    }

    // Higher first; SPENT for a route not to try again
    int priority(final Route route) {
        if (isSpent(route)) {
            return SPENT;
        }
        return tier(route) + route.getFound() * 3 - route.getTries() - route.getBounces();
    }

    private int tier(final Route route) {
        final String key = Urls.shown(route.key());
        if (makers.goesFirst(key, this::isMaking)) {
            return 4 * STEP + makers.rank(key);
        }
        if (route.getAnswered() > 0) {
            return 0;
        }
        if (route.isUntried()) {
            return 2 * STEP;
        }
        return progressing.contains(route.key()) ? 3 * STEP : STEP;
    }

    // Whether a route that destroys waits: while any other is untried, or another on its path that doesn't destroy has
    // had no 2xx and isn't spent, so a row the explorer made is read and updated before it is removed
    boolean destroysLater(final Route route, final boolean untriedLeft, final Set<String> readFirst) {
        return Words.destroys(route) && (untriedLeft || readFirst.contains(route.getUrl().getPath()));
    }

    // The paths of the routes still to be answered that don't destroy, which a route destroying on the same path
    // waits for; worked out once each time the explorer chooses, as every route is asked about
    Set<String> readFirst() {
        return all.stream().filter(other -> other.getAnswered() == 0 && !isSpent(other) && !Words.destroys(other))
                .map(other -> other.getUrl().getPath()).collect(Collectors.toSet());
    }

    boolean isAllSpent() {
        return all.stream().allMatch(this::isSpent);
    }

    // A foundation run gathers the SQL the prerequisite map is made from: the creates and updates, three tries each at
    // most, so their checks of the body pass and their lookups run, and each read of one row by an id in its path,
    // whose lookup pairs its table with the create on its path; no delete, and no list
    static boolean isSentInAFoundationRun(final Route route) {
        final String method = route.getMethod();
        return "POST".equals(method) || "PUT".equals(method)
                || "GET".equals(method) && !Urls.unfilled(route.getUrl().getPath()).isEmpty();
    }

    // Whether a maker is still to be sent first: no 2xx, two rounds of its fields not yet tried, and not spent
    private boolean isMaking(final String key) {
        if (indexed != all.size()) {
            byKey = all.stream().collect(Collectors.toMap(each -> Urls.shown(each.key()), each -> each,
                    (one, other) -> one));
            indexed = all.size();
        }
        final Route route = byKey.get(key);
        return route != null && route.getAnswered() == 0 && route.getTries() < 2 * (route.getFields().size() + 1)
                && !isSpent(route);
    }

    boolean isSpent(final Route route) {
        if (route.getBounces() >= MOST_BOUNCES || route.getTries() >= mostTries) {
            return true;
        }
        final int allowed = route.getFields().isEmpty() ? 1 : patience + route.getFields().size() + 1;
        return route.getTries() - from.getOrDefault(route.key(), 0) >= allowed;
    }
}
