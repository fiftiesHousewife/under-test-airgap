package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Route;
import java.util.function.Predicate;

// Whether a run has reached a site: a node of the site's method on the site's line
final class SiteGoal implements Predicate<Route> {

    private final String method;
    private final int line;

    SiteGoal(final Site site) {
        this.method = site.getPlace().substring(0, site.getPlace().lastIndexOf('@'));
        this.line = Integer.parseInt(site.getWhere().substring(site.getWhere().lastIndexOf(':') + 1));
    }

    @Override
    public boolean test(final Route r) {
        return r.getEnd().getLine() == line && method.equals(r.getMethod().getOwner() + "." + r.getMethod().getName()
                + r.getMethod().getDesc());
    }
}
