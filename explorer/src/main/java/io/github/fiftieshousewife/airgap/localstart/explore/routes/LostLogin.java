package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

// Whether the explorer has lost its login: after a 2xx, a run of requests to at least three routes that had a 2xx
// before, each now getting 401 or 403, means a request before them deleted, locked or changed the user it signs in as;
// one route's 403s again and again are a rule of its own, as a loan for a client in no group. The explore stops
// there and says which request got the last 2xx, rather than sending thousands more that can only be refused. A 401 or
// 403 to a route that never had a 2xx, such as a file the application serves to no user, neither counts nor breaks it.
public final class LostLogin {

    private static final int IN_A_ROW = 25;
    private static final int ROUTES = 3;
    private final Set<String> refused = new HashSet<>();
    private String lastAnswered = "";
    private String ownPath = "";
    private int refusedInARow;

    void sent(final Route route, final Page page) {
        final int status = page.getStatus();
        if (status == 401 || status == 403) {
            if (route.getAnswered() > 0) {
                refusedInARow++;
                refused.add(route.key());
            }
            return;
        }
        refusedInARow = 0;
        refused.clear();
        if (status / 100 == 2) {
            lastAnswered = Urls.shown(route.key());
        }
    }

    // The path the login's token came from (see HeaderLogin#ownPath): each route known that changes the login is left
    // out, and the route table adds none from now on
    public void madeUnder(final String path, final Collection<Route> known) {
        ownPath = path;
        known.removeIf(this::changes);
    }

    // Whether the route changes the login: one under its path that isn't a GET, as one that ends it or sets the length
    // of the codes it sends
    boolean changes(final Route route) {
        return !ownPath.isEmpty() && !"GET".equals(route.getMethod())
                && route.getUrl().getPath().startsWith(ownPath + "/");
    }

    boolean isLost() {
        return !lastAnswered.isEmpty() && refusedInARow >= IN_A_ROW && refused.size() >= ROUTES;
    }

    // Whether the explore stops for a lost login; if so, the console is told why
    public boolean stops(final Progress progress) {
        final boolean lost = isLost();
        if (lost) {
            progress.row("[!] explore stopped: the last " + IN_A_ROW + " requests got 401 or 403 since " + lastAnswered
                    + " got a 2xx: it may have deleted, locked or changed the user the explorer signs in as");
        }
        return lost;
    }
}
