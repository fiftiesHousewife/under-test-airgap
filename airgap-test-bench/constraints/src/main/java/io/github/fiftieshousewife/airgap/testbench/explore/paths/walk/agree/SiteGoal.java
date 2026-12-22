package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.function.Predicate;

// Whether a run has reached a path's site: a node of the site's method on the site's line
final class SiteGoal implements Predicate<Route> {

    private final ExpectedPath path;

    SiteGoal(final ExpectedPath path) {
        this.path = path;
    }

    @Override
    public boolean test(final Route r) {
        return r.getEnd().getLine() == path.getLine() && path.getMethod()
                .equals(r.getMethod().getOwner() + "." + r.getMethod().getName() + r.getMethod().getDesc());
    }
}
