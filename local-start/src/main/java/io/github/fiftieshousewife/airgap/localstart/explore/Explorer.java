package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.Builder;

/**
 * Explores a running application from outside, as a person clicking everything would, to make it send the SQL it sends
 * only when used. From the start pages, and from the application's own pages read from its war or class path, which
 * name requests no menu may show the explorer's user, it reads every form, link and address in a script, and tries
 * each route with values chosen to differ (see the explore settings): the route that has just made the application
 * send a statement it hadn't sent before is tried again first, and an untried one before one that found nothing. It
 * stops after the most requests allowed, or after a run of tries again that found nothing new. It sends nothing off
 * the application's host and port, nor to an address holding a word to avoid. Each request is logged in {@code
 * explore.jsonl} and kept as a behaviour in {@code behaviours.json} (see {@link Behaviour}, RelativeDates); once
 * approved (see {@link #approvedIn}), each start replays them instead of exploring afresh.
 */
@Builder
public final class Explorer implements Exerciser {

    public static final String LOG = "explore.jsonl";

    private static final List<String> READ = Arrays.asList(".jsp", ".html", ".htm", ".xhtml", RouteTable.DESCRIPTOR,
            RouteTable.FRAGMENT);

    private final ExploreSettings settings;
    private final File record;
    private final File log;
    private final File approved;
    @Builder.Default
    private final Clock clock = Clock.systemDefaultZone();
    @Builder.Default
    private final List<Resource> pages = Collections.emptyList();
    private final RouteTable routes = new RouteTable();
    private final AtomicBoolean logged = new AtomicBoolean();

    /**
     * @param name a file's path in the application's war or class path
     * @return whether it is a file the explorer reads for the requests it names: a JSP or an HTML page, or a web app's
     *     descriptor, which maps its pages and servlets to addresses
     */
    public static boolean reads(final String name) {
        return READ.stream().anyMatch(name::endsWith);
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
        final RelativeDates dates = new RelativeDates(clock);
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true))) {
            if (approved != null && approved.isFile()) {
                new Replay(settings, record, behaviours).relativeTo(dates).run(browser, approved, out);
            } else {
                routes.seed(settings, pages);
                final List<Behaviour> sent = new ArrayList<>();
                out.summary(routes.all(), explore(browser, out, sent));
                Behaviours.write(behaviours, sent, dates);
            }
        }
    }

    // Sends requests until the most allowed, or a run of them that found nothing new, a route's first try not counted
    // in the run, so every route is tried; each kept as a behaviour; how many statements it knows of
    private int explore(final Browser browser, final ExploreLog out, final List<Behaviour> sent) throws IOException {
        final Candidates candidates = new Candidates(settings.getValues(), browser::cookie);
        final Statements statements = Statements.fromNow(record);
        int quiet = 0;
        for (int tried = 0; tried < settings.getRequests() && quiet < settings.getPatience(); tried++) {
            final Route route = routes.next(candidates::isReady);
            final boolean untried = route.isUntried();
            final Map<String, String> values = candidates.forTry(route);
            final Page page = browser.answer(route, values);
            final List<String> gained = statements.gained();
            final int found = statements.fresh();
            routes.counted(route, page, found);
            route.failedBecause(ServerError.of(page.getStatus(), candidates.getLastChanged(), statements.troubled()));
            learn(route, page, candidates);
            out.sent(route, page, found);
            sent.add(Behaviour.sent(route, values, settings.getValues()).answered(page, gained));
            quiet = quietAfter(quiet, found, untried);
        }
        return statements.count();
    }

    // How many requests in a row have found nothing new, a route's first try not counted
    private static int quietAfter(final int quiet, final int found, final boolean untried) {
        if (found > 0) {
            return 0;
        }
        return untried ? quiet : quiet + 1;
    }

    // Keeps the values an answer holds, and the routes it names; a list answered gets the fields of its paging
    private void learn(final Route route, final Page page, final Candidates candidates) {
        Paging.offer(route, page);
        final List<Route> named = PageReader.routes(page);
        candidates.harvest(page, named);
        named.forEach(routes::add);
    }
}
