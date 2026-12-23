package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatedRoutes;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.NamedCreates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.LastMade;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.KeptApplication;
import io.github.fiftieshousewife.airgap.testbench.explore.login.HeaderLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.NewestRows;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The document's creates, each through its handler's graph with the rows it needs made first (see GraphRun), those
// denied again after a login (see HeaderLogin); a route changing one row gets a row made afresh by its create. With a
// stand-in database. Run alone, to measure them, only the creates the settings name run, if they name any.
@Builder
final class CreatesFirst implements Tries.FreshRows, Closeable {

    private final File record;
    private final File document;
    private final File project;
    private final ExploreSettings settings;
    private final RouteTable routes;
    private final Browser browser;
    private final List<String> start;
    private final boolean createsOnly;
    @Builder.Default private final Progress progress = Progress.NONE;
    @Builder.Default private final Predicate<String> sends = Objects::nonNull;
    private final CreateResults results = new CreateResults();
    private final LastMade last = new LastMade();
    private final ParentRows parents = new ParentRows(this::newestOf);
    private final FreshRowsByCreates fresh = FreshRowsByCreates.builder().last(last).parents(parents)
            .resend(this::sent).again(this::ranAgain).newest(this::newestOf).build();
    private Tries tries;
    private HeaderLogin login;
    private List<Behaviour> made;
    private GraphSessions graph;

    // Adds to the behaviours the explorer kept those of every try the creates send, now and for each fresh row
    void run(final Tries sending, final List<Behaviour> kept) throws IOException {
        if (BesideRecord.standIns(record).isEmpty()) {
            progress.row("The creates didn't run: the SQL record has no stand-in database beside it");
            return;
        }
        this.tries = sending;
        this.made = kept;
        final List<Operation> creates = operations().filter(this::isRun).distinct().collect(Collectors.toList());
        results.expecting(creates);
        login = HeaderLogin.of(start, record.getAbsoluteFile().getParentFile(), browser::keepHeader);
        graph = GraphSessions.builder().settings(settings).faults(browser.serverFaults())
                .sender(login.watching(this::sent))
                .app(KeptApplication.Running.builder().record(record).document(document).start(start).project(project)
                        .build())
                .build();
        results.ended(login.after(creates, this::ran, results.again(progress)), progress);
        results.write(record.getAbsoluteFile().getParentFile()).forEach(progress::row);
        login.writeInto(record.getAbsoluteFile().getParentFile());
        login.ownPath(creates).ifPresent(path -> routes.getLogin().madeUnder(path, routes.all()));
    }

    @Override
    public Map<String, String> rowFor(final Route route) throws IOException {
        return tries == null ? Collections.emptyMap() : fresh.rowFor(route);
    }

    // Whether the create, run again from its first try, made a row
    private boolean ranAgain(final String create) throws IOException {
        final List<Operation> operation = operations().filter(each -> each.key().equals(create)).limit(1)
                .collect(Collectors.toList());
        return !operation.isEmpty() && Optional.ofNullable(ran(operation).get(create))
                .filter(next -> next.getStep() == Next.Step.SUCCEEDED).isPresent();
    }

    // Run alone, the creates are those the settings name (see NamedCreates); else every one, for the routes named
    private boolean isRun(final Operation create) {
        return !createsOnly || operations().map(each -> Urls.shown(each.key())).filter(sends)
                .anyMatch(named -> NamedCreates.isUnder(named, Urls.shown(create.key())));
    }

    private Stream<Operation> operations() {
        return routes.all().stream().map(Route::getOperation).filter(Objects::nonNull);
    }

    private Optional<String> newestOf(final String table, final String field) {
        return NewestRows.newestIn(record, table, field);
    }

    @Override
    public boolean putInNewestRow(final List<String> columns, final String value) throws IOException {
        return NewestRows.putInNewestRow(record, columns, value);
    }

    @Override
    public void close() throws IOException {
        if (graph != null) {
            graph.close();
        }
    }

    // How each of the operations' creates ended, run through its handler's graph with the rows it needs made first (see
    // GraphRun), each request sent as the explorer's own try
    private Map<String, Next> ran(final List<Operation> creates) throws IOException {
        return results.ended(new CreatedRoutes(routes::all).withRejections(parents.keep(graph.run(creates.stream()
                .filter(NamedCreates::isCreate)
                .map(Operation::key)
                .collect(Collectors.toList())))), progress);
    }

    // A create's try, sent as the explorer's own; its route is the creates' alone from then on
    private TrySent sent(final String route, final Map<String, String> body, final Sent request) throws IOException {
        final Route create = new CreatedRoutes(routes::all).of(route);
        routes.getBudget().created(create.key());
        results.tried(route);
        final Map.Entry<Behaviour, Page> answered = tries.created(create, body, request);
        made.add(answered.getKey());
        final Page page = answered.getValue();
        last.sent(route, page.getStatus(), new AbstractMap.SimpleImmutableEntry<>(body, request));
        return TrySent.builder().status(page.getStatus()).text(page.getBody()).requestId(page.getRequestId()).build();
    }
}
