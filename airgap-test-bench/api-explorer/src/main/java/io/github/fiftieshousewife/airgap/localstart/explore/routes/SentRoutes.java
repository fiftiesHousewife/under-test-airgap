package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Locale;

// Whether the explorer may send a route, by the explore settings: its address allowed, its method one the JDK's HTTP
// client sends, so not PATCH, the button it presses named by no word to avoid, such as a test that sends a message,
// and in a foundation run, a route that run sends
final class SentRoutes {

    private SentRoutes() {
    }

    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "A button is matched to the words to avoid in any"
            + " case, so that more is avoided, never less")
    static boolean allows(final ExploreSettings settings, final Route route) {
        final String button = route.getButton().toLowerCase(Locale.ROOT);
        return settings.allows(route.getUrl()) && !"PATCH".equals(route.getMethod())
                && settings.getAvoid().stream().noneMatch(button::contains) && isSentInThisRun(settings, route);
    }

    private static boolean isSentInThisRun(final ExploreSettings settings, final Route route) {
        return !settings.isFoundation() || Words.isSentInAFoundationRun(route);
    }
}
