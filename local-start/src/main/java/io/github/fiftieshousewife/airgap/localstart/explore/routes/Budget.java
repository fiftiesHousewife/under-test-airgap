package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.prerequisites.MakersFirst;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// How the explorer spends its requests. First a route whose OptionalCheck is due, spent or not; then a create an
// earlier run's prerequisite map names as a maker (see MakersFirst), with no 2xx yet, once the makers it needs are
// done, for two rounds of its fields. Then a route with no 2xx whose last try made progress (a correction taken from
// its response, or new SQL on a 2xx), so a create being corrected gets its 2xx before the routes that need its rows;
// then each route not yet tried; then routes with no 2xx; last, routes with a 2xx that don't destroy, for more SQL. A
// route is spent once it makes no progress for a round of its fields and the settings' patience; a write to a table in
// which its queries found no row puts it in front again, each time rows offer its fields a newer value. A route sent
// back to a start page again and again, or tried 20 times (three in a foundation run, and most routes with a 2xx have
// had it by then), or twice as many while a chop is on for it (BinaryChops, whose tries each find more), is spent for
// good, as is one with no fields once tried, or one that destroys with a 2xx (see Words). One with no 2xx waits while
// a value it sent found no row in a still empty table, unless its last try made progress: it may leave the value out,
// and the lookup may be a create's check on its own table. The exploring ends when every route is spent.
final class Budget {

    static final int SPENT = Integer.MIN_VALUE / 2;
    static final int MOST_FOUNDATION_TRIES = 3;
    static final int MOST_TRIES = 20;
    private static final int STEP = 1_000_000;
    private static final int MOST_BOUNCES = 3;
    private final int patience;
    private final int mostTries;
    private final Collection<Route> all;
    private final Map<String, Integer> from = new HashMap<>();
    private final Set<String> progressing = new HashSet<>();
    private final Set<String> wokenFor = new HashSet<>();
    private final MakersFirst makers;
    private SqlFacts facts = SqlFacts.NONE;
    private Predicate<String> chopping = ignoredKey -> false;
    private Map<String, Route> byKey = Collections.emptyMap();
    private int indexed = -1;

    Budget(final ExploreSettings settings, final Collection<Route> all, final MakersFirst makers) {
        this.patience = settings.getPatiencePerRoute();
        this.mostTries = settings.isFoundation() ? MOST_FOUNDATION_TRIES : MOST_TRIES;
        this.all = all;
        this.makers = makers.targeting(settings.getRoutes());
    }

    // Notes a try: progress if it found something
    void counted(final Route route, final int found) {
        progressing.remove(route.key());
        if (found > 0) {
            progressing.add(route.key());
            from.put(route.key(), route.getTries());
        }
    }

    // Puts in front each route with no 2xx that found no row in a table just written, once for each newer value
    void wrote(final Set<String> tables, final SqlFacts sql, final Predicate<String> chopped) {
        facts = sql;
        chopping = chopped;
        if (!tables.isEmpty()) {
            all.stream().filter(each -> each.getAnswered() == 0).forEach(each -> {
                if (facts.foundEmpty(each.key()).stream().filter(tables::contains)
                        .anyMatch(table -> wokenFor.add(String.join(" ", each.key(), table,
                                facts.newestOffered(each.key(), each.getFields().keySet()))))) {
                    from.put(each.key(), each.getTries());
                    progressing.add(each.key());
                }
            });
        }
    }

    // Whether an unspent route waits: unready, or for a row (see the class comment)
    boolean waits(final Route route, final boolean unready) {
        return !isSpent(route) && (unready || waitsForARow(route));
    }

    private boolean waitsForARow(final Route route) {
        return route.getAnswered() == 0 && !progressing.contains(route.key()) && !facts.lacking(route.key()).isEmpty();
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
        return route.isUntried() ? 2 * STEP : (progressing.contains(route.key()) ? 3 * STEP : STEP);
    }

    // An unspent route that destroys waits while a route is untried, or one unanswered on its path or under it reads
    boolean destroysLater(final Route route, final boolean untriedLeft, final Set<String> readFirst) {
        final String path = route.getUrl().getPath();
        return Words.destroys(route) && !isSpent(route) && (untriedLeft
                || readFirst.stream().anyMatch(other -> other.equals(path) || other.startsWith(path + "/")));
    }

    // The paths of the routes still to be answered that don't destroy; worked out once each time the explorer chooses
    Set<String> readFirst() {
        return all.stream().filter(other -> other.getAnswered() == 0 && !isSpent(other) && !Words.destroys(other))
                .map(other -> other.getUrl().getPath()).collect(Collectors.toSet());
    }

    boolean isAllSpent() {
        return all.stream().allMatch(this::isSpent);
    }

    // Whether a maker is still to be sent first: no 2xx, two rounds of its fields not yet tried, and not spent
    private boolean isMaking(final String key) {
        if (indexed != all.size()) {
            byKey = all.stream().collect(Collectors.toMap(each -> Urls.shown(each.key()), each -> each,
                    (one, ignoredOther) -> one));
            indexed = all.size();
        }
        final Route route = byKey.get(key);
        return route != null && route.getAnswered() == 0 && route.getTries() < 2 * (route.getFields().size() + 1)
                && !isSpent(route);
    }

    boolean isSpent(final Route route) {
        final int allowed = route.getFields().isEmpty() ? 1 : patience + route.getFields().size() + 1;
        return !route.getCheck().isDue() && (isSpentForGood(route)
                || route.getTries() - from.getOrDefault(route.key(), 0) >= allowed);
    }

    private boolean isSpentForGood(final Route route) {
        final int most = mostTries * (chopping.test(route.key()) ? 2 : 1);
        return route.getBounces() >= MOST_BOUNCES || route.getTries() >= most || Words.destroyedOnce(route)
                || !makers.sends(Urls.shown(route.key()));
    }
}
