package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatedRoutes;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.LastMade;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.NamedCreates;
import io.github.fiftieshousewife.airgap.testbench.explore.login.HeaderLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.NewestRows;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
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

// The document's creates, first by depth (see CreatesByDepth) and tables (see CreatesRun), those denied again after a
// login (see HeaderLogin); a route changing one row gets a row made afresh by its create. With a stand-in database.
// Run alone, to measure them, only the creates the settings name run, if they name any, with their parents'.
@Builder
final class CreatesFirst implements Tries.FreshRows {

    private final File record;
    private final RouteTable routes;
    private final Browser browser;
    private final Clock clock;
    private final List<String> start;
    private final boolean staged;
    @Builder.Default private final Progress progress = Progress.NONE;
    @Builder.Default private final Predicate<String> sends = Objects::nonNull;
    private final CreateResults results = new CreateResults();
    private final LastMade last = new LastMade();
    private final MadeRows madeRows = new MadeRows();
    private final ParentRows parents = new ParentRows(this::newestOf);
    private final FreshRowsByCreates fresh = FreshRowsByCreates.builder().last(last).parents(parents)
            .resend(this::sent).again(this::ranAgain).newest(this::newestOf).build();
    private Tries tries;
    private HeaderLogin login;
    private List<Behaviour> made;
    private int runs;

    // Adds to the behaviours the explorer kept those of every try the creates send, now and for each fresh row
    void run(final Tries sending, final List<Behaviour> kept) throws IOException {
        if (StandInDatabases.beside(record).isEmpty()) {
            progress.row("The creates didn't run: the SQL record has no stand-in database beside it");
            return;
        }
        this.tries = sending;
        this.made = kept;
        final List<Operation> creates = operations().filter(this::isRun).distinct().collect(Collectors.toList());
        results.expecting(creates);
        login = HeaderLogin.of(start, record.getAbsoluteFile().getParentFile(), browser::keepHeader);
        try (StagedCreates stages = staged ? stages() : null) {
            results.ended(login.after(creates, each -> stages == null ? CreatesByDepth.run(each, parents, this::ran)
                    : stages.run(each), results.again(progress)), progress);
        }
        results.write(record.getAbsoluteFile().getParentFile()).forEach(progress::row);
        login.writeInto(record.getAbsoluteFile().getParentFile());
        login.ownPath(creates).ifPresent(path -> routes.getLogin().madeUnder(path, routes.all()));
    }

    // The creates run in order, then each that failed, in isolation from a stage's starting rows (see StagedCreates)
    private StagedCreates stages() {
        return StagedCreates.builder().record(record).today(LocalDate.now(clock)).start(start)
                .posts(operations().filter(CreatesByDepth::isCreate).filter(this::isRun).collect(Collectors.toList()))
                .user(browser::loggedInAs).runNames(browser.serverFaults()::nextRun).sender(login.watching(this::sent))
                .progress(progress).parents(parents).inOrder(this::ran)
                .each((create, next) -> results.ended(Collections.singletonMap(create, next), progress)).build();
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
        return !staged || operations().map(each -> Urls.shown(each.key())).filter(sends)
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

    // How each create ended, run with a salt of its own, so the markers it sends differ from an earlier run's
    private Map<String, Next> ran(final List<Operation> creates) throws IOException {
        try {
            return results.ended(new CreatedRoutes(routes::all).withRejections(parents.keep(CreatesRun.builder()
                    .creates(creates).others(operations().collect(Collectors.toList())).start(start).record(record)
                    .salt(Long.toString(clock.millis(), Character.MAX_RADIX) + runs++).today(LocalDate.now(clock))
                    .sender(login.watching(this::sent)).paths(parents::of).faults(browser.serverFaults())
                    .user(browser.loggedInAs()).madeRows(madeRows).endsTheSurvey(login::endsTheSurvey)
                    .handlers(routes.getHandlers()).build().run())), progress);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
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
