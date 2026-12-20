package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// Picks the route to try next (see RouteTable#next), passing over one whose address holds a part of its path in
// braces, {clientId} or its escape, that no value can fill: a link written as a template, or an operation's path
// parameter it doesn't declare. Such a route is not sent, nor kept as a behaviour: it is taken out of the table, and
// the console says which and why. Only an operation's path parameter is filled, and every try gives each a value (see
// Candidates#forTry).
final class Unfilled {

    private final RouteTable routes;
    private final Progress progress;

    Unfilled(final RouteTable routes, final Progress progress) {
        this.routes = routes;
        this.progress = progress;
    }

    // The next route whose path can be filled; none once every route left is spent
    Optional<Route> next(final Predicate<Route> ready) {
        Route route = routes.next(ready);
        for (List<String> left = leftIn(route); !left.isEmpty(); left = leftIn(route)) {
            routes.all().remove(route);
            progress.row("[!] explore: skipped " + Urls.shown(route.key()) + ", with no value for its path's "
                    + String.join(", ", left));
            if (routes.all().isEmpty() || routes.getBudget().isAllSpent()) {
                return Optional.empty();
            }
            route = routes.next(ready);
        }
        return Optional.of(route);
    }

    static List<String> leftIn(final Route route) {
        return Urls.unfilled(route.getUrl().getPath()).stream().filter(name -> route.getOperation() == null
                || !route.getOperation().isInPath(name)).collect(Collectors.toList());
    }
}
