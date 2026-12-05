package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * Explores a running application from outside, as a person clicking everything would, to make it send the SQL it sends
 * only when used. It starts from the start pages, the application's own pages (read from its war, class path or a web
 * app kept in the project, each also requested at its own address) and each address its descriptors map, so it reaches
 * pages no menu shows; it reads every form, button, link and address in a script, and tries each route with values
 * chosen to differ (see Candidates), in an order that keeps what other pages need (see RouteTable). It stops after the
 * most requests allowed, or after a run of tries that found nothing new. It sends nothing off the application's host
 * and port, nor to an address or a button holding a word to avoid. Each request is logged in {@code explore.jsonl} and
 * kept as a behaviour in {@code behaviours.json} (see {@link Behaviour}, RelativeDates); once approved (see
 * {@link #approvedIn}), each start replays them instead of exploring afresh.
 */
@Builder
public final class Explorer implements Exerciser {

    public static final String LOG = "explore.jsonl";
    public static final String BEHAVIOURS = Behaviours.FILE;

    static final String DESCRIPTOR = "WEB-INF/web.xml";
    static final String FRAGMENT = "META-INF/web-fragment.xml";
    private static final Pattern URL_PATTERN = Pattern.compile("<url-pattern>\\s*(/[^<*\\s]*)\\s*</url-pattern>");
    private static final List<String> SERVED_FROM_ROOT = Arrays.asList("META-INF/resources/", "static/", "public/",
            "resources/");
    private static final List<String> NEVER_SERVED = Arrays.asList("WEB-INF/", "META-INF/", "templates/");

    private static final List<String> READ = Arrays.asList(".jsp", ".html", ".htm", ".xhtml", DESCRIPTOR,
            FRAGMENT);

    private final ExploreSettings settings;
    private final File record;
    private final File routes;
    private final File log;
    private final File approved;
    @Builder.Default
    private final Clock clock = Clock.systemDefaultZone();
    @Builder.Default
    private final List<Resource> pages = Collections.emptyList();
    @Builder.Default
    private final Progress progress = Progress.NONE;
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
        browser.awaitAnswer(Urls.resolve(settings.getBase(), settings.getStart().get(0)));
        final File behaviours = new File(log.getAbsoluteFile().getParentFile(), Behaviours.FILE);
        final RelativeDates dates = new RelativeDates(clock);
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true)).showing(progress, settings.getRequests())) {
            if (approved != null && approved.isFile()) {
                new Replay(settings, record, behaviours).relativeTo(dates).run(browser, approved, out);
            } else {
                Behaviours.write(behaviours, explore(browser, out, RouteTable.seeded(settings, pages, routes)), dates);
            }
        }
    }

    // Sends requests until the most allowed, or a run of them that found nothing new, a route's first try not counted
    // in the run, so every route is tried; logs each and a summary; returns each as a behaviour
    private List<Behaviour> explore(final Browser browser, final ExploreLog out, final RouteTable routes)
            throws IOException {
        final Candidates candidates = new Candidates(settings.getValues(), browser::cookie);
        final Statements statements = Statements.fromNow(record);
        final List<Behaviour> sent = new ArrayList<>();
        while (sent.size() < settings.getRequests() && routes.triesInARowFindingNothing() < settings.getPatience()) {
            final Route route = routes.next(candidates::isReady);
            final Map<String, String> values = candidates.forTry(route);
            final Page page = browser.answer(route, values);
            final List<String> gained = statements.gained();
            final Map.Entry<String, String> changed = Candidates.changedIn(route, values);
            route.failedBecause(ServerError.of(page.getStatus(), changed, statements.troubled()));
            routes.counted(route, page, statements.fresh());
            learn(route, page, candidates).forEach(routes::add);
            out.sent(route, page, statements.fresh());
            sent.add(Behaviour.sent(route, values, settings.getValues()).answered(page, gained));
        }
        out.summary(routes.all(), statements.count());
        return sent;
    }


    // Keeps the values an answer holds, and returns the routes it names; a list answered gets the fields of its paging
    private static List<Route> learn(final Route route, final Page page, final Candidates candidates) {
        PageReader.offerPaging(route, page);
        final List<Route> named = PageReader.routes(page);
        candidates.harvest(page, named);
        return named;
    }

    // Each address a descriptor maps exactly; else a page's own, if it can be requested
    static List<String> addressesOf(final Resource page) {
        final String name = page.getName();
        return name.endsWith(DESCRIPTOR) || name.endsWith(FRAGMENT) ? mapped(page.getText()) : ownAddress(name);
    }

    private static List<String> mapped(final String descriptor) {
        final List<String> addresses = new ArrayList<>();
        final Matcher mapped = URL_PATTERN.matcher(descriptor);
        while (mapped.find()) {
            addresses.add(mapped.group(1));
        }
        return addresses;
    }

    // Its path, as a container or Spring Boot serves it: one in a jar's META-INF/resources, or in static, public or
    // resources on the class path, from the root; none under WEB-INF, nor a template, which is never served itself
    private static List<String> ownAddress(final String name) {
        final String served = SERVED_FROM_ROOT.stream().filter(name::startsWith).findFirst()
                .map(folder -> name.substring(folder.length())).orElse(name);
        final boolean never = served.equals(name) && NEVER_SERVED.stream().anyMatch(name::startsWith)
                || name.contains("/WEB-INF/");
        return never ? Collections.emptyList() : Collections.singletonList("/" + served);
    }
}
