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

// How the explorer spends its requests. First a route whose OptionalCheck is due; then a create an earlier run's
// prerequisite map names as a maker (see MakersFirst), with no 2xx yet, once the makers it needs are done, for two
// rounds of its fields. Then a route with no 2xx whose last try made progress (a new statement or correction), so a
// create being corrected gets its 2xx before the routes that need its rows; then each route not yet tried; then routes
// with no 2xx; last, routes with a 2xx, for more SQL. A route is spent once it makes no progress for a round of its
// fields and the settings' patience. A route's first 2xx wakes the spent, a few times at most; a write to a table in
// which a route's queries found no row puts that route in front, once a table. A route sent back to a start page again
// and again, or tried 200 times (three in a foundation run), is spent for good, as is one with no fields once tried.
// The exploring ends when every route is spent.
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

    // Puts in front each route with no 2xx that found no row in a table just written, once a table
    void wrote(final Set<String> tables, final Function<String, Set<String>> foundEmpty) {
        if (!tables.isEmpty()) {
            all.stream().filter(each -> each.getAnswered() == 0).forEach(each -> {
                final Set<String> lacked = new HashSet<>(foundEmpty.apply(each.key()));
                lacked.retainAll(tables);
                if (lacked.stream().anyMatch(table -> wokenFor.add(each.key() + " " + table))) {
                    from.put(each.key(), each.getTries());
                    progressing.add(each.key());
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
        if (route.getCheck().isDue()) {
            return 5 * STEP;
        }
        if (makers.goesFirst(key, this::isMaking)) {
            return 4 * STEP + makers.rank(key);
        }
        return route.getAnswered() > 0 ? 0 : unansweredTier(route);
    }

    private int unansweredTier(final Route route) {
        if (route.isUntried()) {
            return 2 * STEP;
        }
        return progressing.contains(route.key()) ? 3 * STEP : STEP;
    }

    // A destroying route waits while any route is untried, or one on its path that doesn't destroy is unanswered
    boolean destroysLater(final Route route, final boolean untriedLeft, final Set<String> readFirst) {
        return Words.destroys(route) && (untriedLeft || readFirst.contains(route.getUrl().getPath()));
    }

    // The paths of the routes still to be answered that don't destroy; worked out once each time the explorer chooses
    Set<String> readFirst() {
        return all.stream().filter(other -> other.getAnswered() == 0 && !isSpent(other) && !Words.destroys(other))
                .map(other -> other.getUrl().getPath()).collect(Collectors.toSet());
    }

    boolean isAllSpent() {
        return all.stream().allMatch(this::isSpent);
    }

    // A foundation run gathers the SQL for the prerequisite map: creates and updates, three tries each at most, and
    // reads of one row by an id in the path, whose lookup pairs its table with the create on its path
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
