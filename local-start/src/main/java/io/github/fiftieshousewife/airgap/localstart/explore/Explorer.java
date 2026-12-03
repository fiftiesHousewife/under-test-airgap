package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Resource;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.Builder;

/**
 * Explores a running application from outside, as a person clicking everything would, to make it send the SQL it
 * sends only when used. From the start pages, and from the application's own pages read from its war or class path,
 * which name requests no menu may show the explorer's user, it reads every form, link and address in a script, and
 * tries each route with values chosen to differ (see the explore settings): the route that has just made the
 * application send a statement it hadn't sent before is tried again first, and an untried one before one that found
 * nothing. It stops after the most requests allowed, or after a run of them that found nothing new. It sends nothing
 * off the application's host and port, and requests no address holding a word to avoid. Each start is explored afresh,
 * since what one start couldn't reach, the next may. Each request is logged in {@code explore.jsonl}, each start's
 * after the last's.
 */
@Builder
public final class Explorer implements Exerciser {

    private static final int FIRST = 1_000;
    private final ExploreSettings settings;
    private final File record;
    private final File log;
    @Builder.Default
    private final List<Resource> pages = Collections.emptyList();
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();
    private final AtomicBoolean logged = new AtomicBoolean();

    @Override
    public void run() throws IOException, InterruptedException {
        final Browser browser = new Browser(settings.getBase());
        browser.awaitAnswer(new URL(settings.getBase(), settings.getStart().get(0)));
        seed();
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true))) {
            out.summary(routes.values(), explore(browser, out));
        }
    }

    // Sends requests until the most allowed, or a run of them that found nothing new; how many statements it knows of
    private int explore(final Browser browser, final ExploreLog out) throws IOException {
        final Candidates candidates = new Candidates(settings.getValues());
        final Statements statements = new Statements(record);
        statements.newOnes();
        int quiet = 0;
        for (int sent = 0; sent < settings.getRequests() && quiet < settings.getPatience(); sent++) {
            final Route route = routes.values().stream().max(Comparator.comparingInt(this::priority))
                    .orElseThrow(IllegalStateException::new);
            final Page page = sent(browser, route, candidates);
            final int found = statements.newOnes();
            counted(route, page, found);
            learn(route, page, candidates);
            out.sent(route, page, found);
            quiet = found > 0 ? 0 : quiet + 1;
        }
        return statements.count();
    }

    // The start pages, and every route the application's own pages name, read as from its root
    private void seed() throws IOException {
        routes.clear();
        for (final String start : settings.getStart()) {
            final URL url = new URL(settings.getBase(), start);
            starts.add(url.getPath());
            add(new Route("GET", url));
        }
        for (final Resource page : pages) {
            PageReader.routes(new Page(new URL(settings.getBase(), "/"), 0, page.getText())).forEach(this::add);
        }
    }

    // The route's answer, or status 0 and no body if it wasn't answered, so one failed request doesn't end the rest
    private static Page sent(final Browser browser, final Route route, final Candidates candidates) {
        try {
            return browser.send(route, candidates.forTry(route));
        } catch (IOException unanswered) {
            return new Page(route.getUrl(), 0, "");
        }
    }

    // First a form the settings give values for, such as a login, so what is behind it is reached; then by the route's
    // own
    private int priority(final Route route) {
        final boolean known = route.getFields().keySet().stream().anyMatch(settings.getValues()::containsKey);
        return route.priority() + (known && route.getTries() == 0 ? FIRST : 0);
    }

    // A try, unless the request was sent back to a start page, such as the login, from another
    private void counted(final Route route, final Page page, final int found) {
        final String ended = page.getUrl().getPath();
        final boolean back = !ended.equals(route.getUrl().getPath()) && starts.contains(ended);
        if (back && found == 0) {
            route.bounced();
        } else {
            route.tried(found, page.getStatus());
        }
    }

    // Keeps the values an answer holds, and the routes it names; a list answered gets the fields of its paging
    private void learn(final Route route, final Page page, final Candidates candidates) {
        Paging.offer(route, page);
        candidates.harvest(page.getBody());
        PageReader.routes(page).forEach(this::add);
    }

    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "An address is matched to the words to avoid in"
            + " any case, so that more is avoided, never less")
    private void add(final Route route) {
        final URL url = route.getUrl();
        final String address = url.toString().toLowerCase(Locale.ROOT);
        final boolean own = settings.getBase().getHost().equals(url.getHost())
                && settings.getBase().getPort() == url.getPort();
        if (own && settings.getAvoid().stream().noneMatch(address::contains)) {
            routes.merge(route.key(), route, (kept, other) -> {
                kept.merge(other);
                return kept;
            });
        }
    }
}
