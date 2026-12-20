package io.github.fiftieshousewife.airgap.testbench.explore;


import io.github.fiftieshousewife.airgap.testbench.classpath.Resource;
import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.dates.RelativeDates;
import io.github.fiftieshousewife.airgap.testbench.explore.mismatches.ValueMismatches;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Candidates;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.DriveStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SchemaRows;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.TableClasses;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocuments;
import io.github.fiftieshousewife.airgap.testbench.openapi.GivenBody;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.servers.Login;
import io.github.fiftieshousewife.airgap.testbench.starting.Exerciser;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.Builder;
import static io.github.fiftieshousewife.airgap.testbench.explore.ValueTokens.given;

/**
 * Explores a running application from outside, as a person clicking everything would, to make it send the SQL it sends
 * only when used. It starts from the start pages, the application's own pages (from its war, class path or a web app in
 * the project, each also requested at its own address) and each address its descriptors map; reads every form, button,
 * link and address in a script; and tries each route with values chosen to differ (see Candidates), in the order its
 * budget spends its requests (see Budget): only to its host and port, skipping each address holding a word to avoid.
 * Each request is logged in {@code explore.jsonl} and kept as a behaviour in {@code behaviours.json} (see
 * {@link Behaviour}, RelativeDates); once approved (see {@link #approvedIn}), each start replays them. With
 * {@code createsOnly}, it runs the API document's creates (see CreatesFirst) and sends nothing else, to measure them:
 * in order, then each at the top level that failed, in isolation from a stage's starting rows (see StagedCreates).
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
    @Builder.Default private final Login login = Login.NONE;
    @Builder.Default private final List<String> start = Collections.emptyList();
    private final boolean createsOnly;
    private final AtomicBoolean logged = new AtomicBoolean();

    public static File approvedIn(final File project) {
        return new File(project, Behaviours.APPROVED);
    }

    @Override
    public void run() throws IOException, InterruptedException {
        final Browser browser = new Browser(settings, login, new ServerFaults(folder(), DriveStamp.of(clock)));
        browser.awaitAnswer(Urls.resolve(settings.getBase(), settings.getStart().get(0)));
        browser.logIn(Urls.resolve(settings.getBase(), settings.getStart().get(0)));
        final File behaviours = new File(folder(), Behaviours.FILE);
        final RelativeDates dates = new RelativeDates(clock);
        final List<Operation> operations = operations(browser);
        SchemaRows.of(record).forEach(progress::row);
        try (ExploreLog out = new ExploreLog(log, logged.getAndSet(true)).showing(progress, clock)) {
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

    private File folder() {
        return log.getAbsoluteFile().getParentFile();
    }

    // The operations the application's API document describes, told to the console; none if it has none
    private List<Operation> operations(final Browser browser) throws IOException {
        final List<Operation> operations = GivenBody.applied(ApiDocuments.builder().named(settings.getOpenapi())
                .project(project).onClassPath(documents).base(settings.getBase()).fetch(browser::text)
                .keptAs(new File(folder(), "api-document.json")).build().operations(), settings.getBodies());
        if (!operations.isEmpty()) {
            progress.row("explore: " + operations.size() + " operations in the API document");
        }
        return operations;
    }

    // Sends and logs requests within the limits (see isWithinLimits, Tries); each behaviour is made before it is
    // corrected
    private List<Behaviour> explore(final Browser browser, final ExploreLog out, final RouteTable routes)
            throws IOException {
        final Statements statements = Statements.fromNow(record).meetingData().mapping();
        final CreatesFirst creates = CreatesFirst.builder().record(record).routes(routes).browser(browser).clock(clock)
                .start(start).staged(createsOnly).progress(progress).sends(settings::sends).build();
        final Tries tries = Tries.builder().fresh(creates).browser(browser).out(out).routes(routes)
                .statements(statements)
                .candidates(new Candidates(settings.getValues(), browser::cookie, statements.facts()))
                .subjects(Subjects.of(this.routes, Urls.root(settings.getBase()))).progress(progress)
                .tokens(given(settings.getValues())).build();
        final List<Behaviour> sent = signedIn(tries);
        creates.run(tries, sent);
        while (!createsOnly && isWithinLimits(sent.size(), routes, out)) {
            tries.next().ifPresent(sent::add);
        }
        ended(out, routes, statements);
        return sent;
    }

    // The sign-in the settings hold, the first behaviour, so a test of any later one signs in first too (see Setups)
    private List<Behaviour> signedIn(final Tries tries) throws IOException {
        final Optional<Route> login = Requests.login(settings);
        return new ArrayList<>(login.isPresent()
                ? Collections.singletonList(tries.sent(login.get(), settings.getValues())) : Collections.emptyList());
    }

    // Sums up the run in the log, writes the maps beside it (see Prerequisites), and shows the first rows to make
    private void ended(final ExploreLog out, final RouteTable routes, final Statements statements) throws IOException {
        out.summary(routes.all(), statements.count());
        Prerequisites.written(statements, folder(), record).forEach(progress::row);
        ValueMismatches.written(log, new File(folder(), SourcesLog.FILE)).forEach(progress::row);
    }

    // Whether another request may be sent: not once the login is lost or every route is spent (see Budget); else the
    // most is worked out again from the routes known now, which grow as responses name more, for the console's bar
    private boolean isWithinLimits(final int sentSoFar, final RouteTable routes, final ExploreLog out) {
        final int most = settings.mostRequests(routes.all().size());
        out.limitedTo(most);
        return !routes.getLogin().stops(progress) && sentSoFar < most && !routes.getBudget().isAllSpent();
    }
}
