package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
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
 * after the last's. Each request is kept as a behaviour, in {@code behaviours.json} beside the log: what was sent, what
 * the application answered and the SQL it first sent. Once a person approves them, by copying the file to {@code
 * testing/airgap-behaviours.json} (see {@link #approvedIn}), each start replays them instead of exploring, and the
 * log's last line says which answered otherwise.
 */
@Builder
public final class Explorer implements Exerciser {

    private static final int FIRST = 1_000;
    private final ExploreSettings settings;
    private final File record;
    private final File log;
    private final File approved;
    @Builder.Default
    private final List<Resource> pages = Collections.emptyList();
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();
    private final AtomicBoolean logged = new AtomicBoolean();

    /**
     * @param name a file's path in the application's war or class path
     * @return whether it is a page the explorer reads for the requests it names: a JSP or an HTML page
     */
    public static boolean reads(final String name) {
        return name.endsWith(".jsp") || name.endsWith(".html") || name.endsWith(".htm") || name.endsWith(".xhtml");
    }

    /**
     * @param project the project's folder
     * @return where its approved behaviours are kept
     */
    public static File approvedIn(final File project) {
        return new File(project, Behaviours.APPROVED);
    }

    @Override
    public void run() throws IOException, InterruptedException {
        final Browser browser = new Browser(settings);
        browser.awaitAnswer(new URL(settings.getBase(), settings.getStart().get(0)));
        final File behaviours = new File(log.getAbsoluteFile().getParentFile(), Behaviours.FILE);
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true))) {
            if (approved != null && approved.isFile()) {
                new Replay(settings, record, behaviours).run(browser, approved, out);
            } else {
                seed();
                final List<Behaviour> sent = new ArrayList<>();
                out.summary(routes.values(), explore(browser, out, sent));
                Behaviours.write(behaviours, sent);
            }
        }
    }

    // Sends requests until the most allowed, or a run of them that found nothing new, each kept as a behaviour; how
    // many statements it knows of
    private int explore(final Browser browser, final ExploreLog out, final List<Behaviour> sent) throws IOException {
        final Candidates candidates = new Candidates(settings.getValues());
        final Statements statements = new Statements(record);
        statements.gained();
        int quiet = 0;
        for (int tried = 0; tried < settings.getRequests() && quiet < settings.getPatience(); tried++) {
            final Route route = routes.values().stream().max(Comparator.comparingInt(this::priority))
                    .orElseThrow(IllegalStateException::new);
            final Map<String, String> values = candidates.forTry(route);
            final Page page = browser.answer(route, values);
            final List<String> gained = statements.gained();
            final int found = statements.fresh();
            counted(route, page, found);
            learn(route, page, candidates);
            out.sent(route, page, found);
            sent.add(Behaviour.sent(route, values, settings.getValues()).answered(page, gained));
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

    private void add(final Route route) {
        if (settings.allows(route.getUrl())) {
            routes.merge(route.key(), route, (kept, other) -> {
                kept.merge(other);
                return kept;
            });
        }
    }
}
