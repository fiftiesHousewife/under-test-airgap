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
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    // The next behaviour; none once every route is spent
    Optional<Behaviour> next() throws IOException {
        final Optional<Map.Entry<Route, Map<String, String>>> chosen = repeats.next(routes, candidates,
                () -> new Unfilled(routes, progress).next(candidates::isReady));
        return chosen.isPresent() ? Optional.of(sent(chosen.get())) : Optional.empty();
    }

    private Behaviour sent(final Map.Entry<Route, Map<String, String>> next) throws IOException {
        final Route route = next.getKey();
        final Map<String, String> values = next.getValue();
        final Behaviour behaviour = out.sending(Behaviour.sent(route, values, tokens));
        final Page page = repeats.kept(route.key(), values, statements.gained(route.key(), values,
                browser.answer(route, values)));
        out.failed(route, ServerError.of(page, Turns.changedIn(route, values), statements.troubled()), page);
        routes.counted(route, page, statements.foundIn(page, candidates.correctionsIn(route, page, values)));
        harvested(route, page).forEach(routes::add);
        out.sent(route, page, statements.fresh());
        return subjects.about(behaviour, route).answered(page, statements.lastGained(), wrote());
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
