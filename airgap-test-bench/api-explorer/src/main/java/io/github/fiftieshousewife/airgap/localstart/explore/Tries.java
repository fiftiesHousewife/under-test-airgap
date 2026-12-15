package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.repeats.Repeats;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.PageReader;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Turns;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerError;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Builder;

// The explorer's tries, one request each: the next route and its values (see Repeats, which answers a request the
// same as one sent while nothing was written since), sent and logged; the SQL it caused read; the route counted and
// corrected by the response (see Candidates); the routes the response names added; and the behaviour kept
@Builder
final class Tries {

    private final Browser browser;
    private final ExploreLog out;
    private final RouteTable routes;
    private final Statements statements;
    private final Candidates candidates;
    private final Subjects subjects;
    private final Progress progress;
    private final ValueTokens tokens;
    private final Repeats repeats = new Repeats();
    private final Set<String> readAgain = new HashSet<>();
    @Builder.Default private final FreshRows fresh = ignoredRoute -> Collections.emptyMap();

    // A row made for a route that changes one, so the rows other routes use stay as they are (see CreatesFirst)
    interface FreshRows {

        // The route's path fields, with the key of a row made for it and its parents' keys; none if it gets none
        Map<String, String> rowFor(Route route) throws IOException;

        // Whether the value a read sent is now written in the newest row of a column's table, table.column, it looked
        // it up by
        default boolean putInNewestRow(final List<String> columns, final String value) throws IOException {
            return false;
        }
    }

    // The next behaviour; none once every route is spent
    Optional<Behaviour> next() throws IOException {
        final Optional<Map.Entry<Route, Map<String, String>>> chosen = repeats.next(routes, candidates,
                () -> new Unfilled(routes, progress).next(candidates::isReady));
        if (!chosen.isPresent()) {
            return Optional.empty();
        }
        final Map.Entry<Route, Map<String, String>> next = onFreshRow(chosen.get());
        final Behaviour behaviour = sent(next);
        repeats.keptAs(next.getKey().key(), chosen.get().getValue(), next.getValue());
        return Optional.of(isHeldNow(next, behaviour) ? sent(next) : behaviour);
    }

    // Whether a read whose lookup by a value it sent found no row is to be sent again, once per route: the value is now
    // written in the newest row of the table it looked in (see FreshRows#putInNewestRow)
    private boolean isHeldNow(final Map.Entry<Route, Map<String, String>> sent, final Behaviour behaviour)
            throws IOException {
        return "GET".equals(sent.getKey().getMethod()) && behaviour.getStatus() / 100 != 2 && isWritten(sent)
                && readAgain.add(sent.getKey().key());
    }

    // Whether a value the request sent that its lookup found no row for is now written in a row, if not yet read again;
    // a write, so no response kept before it answers a repeat
    private boolean isWritten(final Map.Entry<Route, Map<String, String>> sent) throws IOException {
        if (readAgain.contains(sent.getKey().key())) {
            return false;
        }
        for (final String field : statements.facts().last().getNotFound()) {
            if (sent.getValue().containsKey(field) && fresh.putInNewestRow(statements.facts()
                    .lookedUpBy(sent.getKey().key(), field), sent.getValue().get(field))) {
                repeats.wrote(true);
                return true;
            }
        }
        return false;
    }

    private Map.Entry<Route, Map<String, String>> onFreshRow(final Map.Entry<Route, Map<String, String>> chosen)
            throws IOException {
        final Map<String, String> values = new LinkedHashMap<>(chosen.getValue());
        values.putAll(fresh.rowFor(chosen.getKey()));
        return new AbstractMap.SimpleImmutableEntry<>(chosen.getKey(), values);
    }

    // A create's try (see CreatesRun), sent as the explorer's own are, its behaviour kept with the request as the
    // create made it; with its response
    Map.Entry<Behaviour, Page> created(final Route route, final Map<String, String> values, final Sent request)
            throws IOException {
        final Behaviour behaviour = out.sending(Behaviour.sent(route, values, tokens)
                .madeAs(request, tokens.tokensOf(values)));
        final Map.Entry<Route, Map<String, String>> next = new AbstractMap.SimpleImmutableEntry<>(route, values);
        final Page page = browser.answer(route, values, request);
        return new AbstractMap.SimpleImmutableEntry<>(answered(next, behaviour, page), page);
    }

    // The route sent with the values given, as the sign-in is
    Behaviour sent(final Route route, final Map<String, String> values) throws IOException {
        return sent(new AbstractMap.SimpleImmutableEntry<>(route, values));
    }

    private Behaviour sent(final Map.Entry<Route, Map<String, String>> next) throws IOException {
        final Behaviour behaviour = out.sending(Behaviour.sent(next.getKey(), next.getValue(), tokens));
        return answered(next, behaviour, browser.answer(next.getKey(), next.getValue()));
    }

    // The response read: logged, its SQL read, the route counted, its values kept and the routes it names added
    private Behaviour answered(final Map.Entry<Route, Map<String, String>> next, final Behaviour behaviour,
            final Page answer) throws IOException {
        final Route route = next.getKey();
        final Map<String, String> values = next.getValue();
        final Page page = repeats.kept(route.key(), values, statements.gained(route.key(), values, answer));
        out.failed(route, ServerError.of(page, Turns.changedIn(route, values), statements.troubled()), page);
        routes.counted(route, page, statements.foundIn(page, candidates.correctionsIn(route, page, values)));
        harvested(route, page).forEach(routes::add);
        out.sent(route, page, statements.fresh());
        return subjects.about(behaviour, route).answered(page, statements.lastGained(), wrote())
                .readingRowsOf(browser.serverFaults().madeWithSql());
    }

    private TableUse wrote() {
        final TableUse used = statements.used();
        routes.wrote(used.getWrites(), statements.facts(), candidates::isChopping);
        repeats.wrote(!used.getWrites().isEmpty());
        return used;
    }

    // Keeps a response's values and returns the routes it names, a list's with its paging fields unless documented
    private List<Route> harvested(final Route route, final Page page) {
        if (route.getOperation() == null) {
            PageReader.offerPaging(route, page);
        }
        final List<Route> named = PageReader.routes(page);
        candidates.harvest(route, page, named);
        return named;
    }
}
