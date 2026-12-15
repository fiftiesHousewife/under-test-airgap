package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatedRoutes;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.LastMade;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.ParentRows;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.login.HeaderLogin;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.NewestRows;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The document's creates, first by depth (see CreatesByDepth) and tables (see CreatesRun), those denied again after a
// login (see HeaderLogin); a route changing one row gets a row made afresh by its create. With a stand-in database.
@Builder
final class CreatesFirst implements Tries.FreshRows {

    private static final Pattern CHANGES_ONE = Pattern.compile("(?:PUT|PATCH|DELETE) (/.*)/\\{([^}/]+)}");
    private final File record;
    private final RouteTable routes;
    private final Browser browser;
    private final Clock clock;
    private final List<String> start;
    @Builder.Default private final Progress progress = Progress.NONE;
    private final CreateResults results = new CreateResults();
    private final Map<String, Map<String, String>> fresh = new HashMap<>();
    private final LastMade last = new LastMade();
    private final MadeRows madeRows = new MadeRows();
    private final ParentRows parents = new ParentRows(this::newestOf);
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
        final List<Operation> creates = operations().distinct().collect(Collectors.toList());
        results.expecting(creates);
        login = HeaderLogin.of(start, record.getAbsoluteFile().getParentFile(), browser::keepHeader);
        results.ended(login.after(creates, each -> CreatesByDepth.run(each, parents, this::ran),
                results.again(progress)), progress);
        results.write(record.getAbsoluteFile().getParentFile()).forEach(progress::row);
        login.writeInto(record.getAbsoluteFile().getParentFile());
        login.ownPath(creates).ifPresent(path -> routes.getLogin().madeUnder(path, routes.all()));
    }

    // The route's path field with a row made for it, and its parents' as the request that made it sent them, once
    @Override
    public Map<String, String> rowFor(final Route route) throws IOException {
        final Optional<Matcher> one = changesOne(route);
        if (one.isPresent() && !fresh.containsKey(route.key())) {
            final String create = "POST " + one.get().group(1);
            fresh.put(route.key(), last.rowOf(create, one.get().group(2), madeBy(create, one.get().group(2))));
        }
        return fresh.getOrDefault(route.key(), Collections.emptyMap());
    }

    // The route's operation's collection and path field, if it updates or deletes one row, once the creates have run
    private Optional<Matcher> changesOne(final Route route) {
        final Matcher one = CHANGES_ONE.matcher(route.getOperation() == null ? "" : route.getOperation().key());
        return tries != null && one.matches() ? Optional.of(one) : Optional.empty();
    }

    // The field's value in a row the create made afresh: its 2xx request sent again, else the create run again
    private Optional<String> madeBy(final String create, final String field) throws IOException {
        final Optional<Map.Entry<Map<String, String>, Sent>> again = last.request(create);
        final boolean madeAgain = again.isPresent() && sent(create, again.get().getKey(), again.get().getValue())
                .getStatus() / 100 == 2 || ranAgain(create);
        return madeAgain ? parents.tableOf(create).flatMap(table -> newestOf(table, field)) : Optional.empty();
    }

    // Whether the create, run again from its first try, made a row
    private boolean ranAgain(final String create) throws IOException {
        final List<Operation> operation = operations().filter(each -> each.key().equals(create)).limit(1)
                .collect(Collectors.toList());
        return !operation.isEmpty() && Optional.ofNullable(ran(operation).get(create))
                .filter(next -> next.getStep() == Next.Step.SUCCEEDED).isPresent();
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
                    .user(browser.loggedInAs()).madeRows(madeRows).endsTheSurvey(login::endsTheSurvey).build().run())),
                    progress);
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
