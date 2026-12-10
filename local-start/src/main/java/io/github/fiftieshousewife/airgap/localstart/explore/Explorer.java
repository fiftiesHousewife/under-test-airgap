package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.dates.RelativeDates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Turns;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.PageReader;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerError;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocuments;
import io.github.fiftieshousewife.airgap.localstart.openapi.GivenBody;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.Builder;

/**
 * Explores a running application from outside, as a person clicking everything would, to make it send the SQL it sends
 * only when used. It starts from the start pages, the application's own pages (from its war, class path or a web app in
 * the project, each also requested at its own address) and each address its descriptors map; reads every form, button,
 * link and address in a script; and tries each route with values chosen to differ (see Candidates), in the order its
 * budget spends its requests (see Budget). It sends only to the application's host and port, and to no address or
 * button holding a word to avoid. Each request is logged in {@code explore.jsonl} and kept as a behaviour in
 * {@code behaviours.json} (see {@link Behaviour}, RelativeDates); once approved (see {@link #approvedIn}), each start
 * replays them instead of exploring afresh.
 */
@Builder
public final class Explorer implements Exerciser {

    public static final String LOG = "explore.jsonl";
    public static final String BEHAVIOURS = Behaviours.FILE;

    private final ExploreSettings settings;
    private final File record;
    private final File routes;
    private final File log;
    private final File approved;
    @Builder.Default private final Clock clock = Clock.systemDefaultZone();
    @Builder.Default private final List<Resource> pages = Collections.emptyList();
    @Builder.Default private final List<Resource> documents = Collections.emptyList();
    private final File project;
    @Builder.Default private final Progress progress = Progress.NONE;
    @Builder.Default private final Map<String, String> headers = Collections.emptyMap();
    private final AtomicBoolean logged = new AtomicBoolean();

    public static File approvedIn(final File project) {
        return new File(project, Behaviours.APPROVED);
    }

    @Override
    public void run() throws IOException, InterruptedException {
        final Browser browser = new Browser(settings, headers);
        browser.awaitAnswer(Urls.resolve(settings.getBase(), settings.getStart().get(0)));
        browser.logIn(Urls.resolve(settings.getBase(), settings.getStart().get(0)));
        final File behaviours = new File(log.getAbsoluteFile().getParentFile(), Behaviours.FILE);
        final RelativeDates dates = new RelativeDates(clock);
        final List<Operation> operations = operations(browser);
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true)).showing(progress)) {
            if (approved != null && approved.isFile()) {
                new Replay(settings, record, behaviours).relativeTo(dates).describedBy(operations)
                        .run(browser, approved, out);
            } else {
                final RouteTable table = RouteTable.seeded(settings, pages, routes);
                operations.forEach(operation -> table.add(Requests.of(operation, settings.getValues().keySet())));
                Behaviours.write(behaviours, explore(browser, out, table), dates);
                TableClasses.write(record, behaviours);
            }
        }
    }

    // The operations the application's API document describes, told to the console; none if it has none
    private List<Operation> operations(final Browser browser) throws IOException {
        final List<Operation> operations = GivenBody.applied(ApiDocuments.builder().named(settings.getOpenapi())
                .project(project).onClassPath(documents).base(settings.getBase()).fetch(browser::text)
                .keptAs(new File(log.getAbsoluteFile().getParentFile(), "api-document.json")).build()
                .operations(), settings.getBodies());
        if (!operations.isEmpty()) {
            progress.row("explore: " + operations.size() + " operations in the API document");
        }
        return operations;
    }

    // Sends requests within the limits (see isWithinLimits); logs each and a summary; returns each as a behaviour,
    // made before a correction can change how its route is sent, so it holds the request as sent
    private List<Behaviour> explore(final Browser browser, final ExploreLog out, final RouteTable routes)
            throws IOException {
        final Statements statements = Statements.fromNow(record).meetingData().mapping();
        final Candidates candidates = new Candidates(settings.getValues(), browser::cookie, statements.facts());
        final List<Behaviour> sent = new ArrayList<>();
        final Subjects subjects = Subjects.of(this.routes, Urls.root(settings.getBase()));
        while (isWithinLimits(sent.size(), routes, out)) {
            final Route route = new Unfilled(routes, progress).next(candidates::isReady);
            final Map<String, String> values = candidates.forTry(route);
            final Behaviour behaviour = Behaviour.sent(route, values, ValueTokens.given(settings.getValues()));
            final Page page = browser.answer(route, values);
            final List<String> gained = statements.gained(route.key(), values, page.getStatus());
            out.failed(route, ServerError.of(page, Turns.changedIn(route, values), statements.troubled()));
            routes.counted(route, page, statements.fresh() + candidates.correctionsIn(route, page, values));
            harvested(route, page, candidates).forEach(routes::add);
            out.sent(route, page, statements.fresh());
            sent.add(subjects.about(behaviour, route).answered(page, gained, wrote(routes, statements)));
        }
        ended(out, routes, statements);
        return sent;
    }

    private static TableUse wrote(final RouteTable routes, final Statements statements) {
        final TableUse used = statements.used();
        routes.wrote(used.getWrites(), statements::foundEmpty);
        return used;
    }

    // Sums up the run in the log, writes the maps beside it (see Prerequisites), and shows the first rows to make
    private void ended(final ExploreLog out, final RouteTable routes, final Statements statements) throws IOException {
        out.summary(routes.all(), statements.count());
        Prerequisites.written(statements, log.getAbsoluteFile().getParentFile(), record).forEach(progress::row);
    }

    // Whether another request may be sent: not once the login is lost or every route is spent (see Budget); else the
    // most is worked out again from the routes known now, which grow as responses name more, for the console's bar
    private boolean isWithinLimits(final int sentSoFar, final RouteTable routes, final ExploreLog out) {
        final int most = settings.mostRequests(routes.all().size());
        out.limitedTo(most);
        return !routes.getLogin().stops(progress) && sentSoFar < most && !routes.isSpent();
    }

    // Keeps the values a response holds, and returns the routes it names; a list gets the fields of its paging, unless
    // an API document describes its route, and so its fields
    private static List<Route> harvested(final Route route, final Page page, final Candidates candidates) {
        if (route.getOperation() == null) {
            PageReader.offerPaging(route, page);
        }
        final List<Route> named = PageReader.routes(page);
        candidates.harvest(route, page, named);
        return named;
    }
}
