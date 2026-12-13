package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.ParentRows;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.RowsUnread;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.RouteTable;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.NewestRows;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The API document's creates, run before the explorer's other tries, those at the top level first, then those under an
// id on the rows their parents made (see CreatesByDepth), each set in the order of its tables (see CreatesRun): each
// try sent as the explorer sends its own (see Tries#created), so it is logged, kept as a behaviour and counted against
// its route, and the values its response holds are offered to later tries. A route that updates or deletes one row,
// such as DELETE /loans/{loanId}, gets a row made afresh for it by its collection's create, so the rows other routes
// use stay as they are. Only where the agent serves a stand-in database over H2's server, which the creates read and
// make rows in.
@Builder
final class CreatesFirst implements Tries.FreshRows {

    private static final Pattern CHANGES_ONE = Pattern.compile("(?:PUT|PATCH|DELETE) (/.*)/\\{([^}/]+)}");

    private final File record;
    private final RouteTable routes;
    private final Browser browser;
    private final Clock clock;
    private final List<String> start;
    private final Map<String, Optional<String>> fresh = new HashMap<>();
    private final ParentRows parents = new ParentRows(this::newestOf);
    private Tries tries;
    private List<Behaviour> made;
    private int runs;

    // Adds to the behaviours the explorer kept those of every try the creates send, now and when a row is made afresh;
    // none if there are no creates or no stand-in database to read
    void run(final Tries sending, final List<Behaviour> kept) throws IOException {
        this.tries = sending;
        this.made = kept;
        if (!StandInDatabases.beside(record).isEmpty()) {
            CreatesByDepth.run(operations().distinct().collect(Collectors.toList()), parents, this::ran);
        }
    }

    // The route's own path field with a row made for it, the first time it is sent: once per route
    @Override
    public Optional<Map.Entry<String, String>> rowFor(final Route route) throws IOException {
        final Optional<Matcher> one = changesOne(route);
        if (!one.isPresent()) {
            return Optional.empty();
        }
        if (!fresh.containsKey(route.key())) {
            fresh.put(route.key(), madeBy("POST " + one.get().group(1), one.get().group(2)));
        }
        return fresh.get(route.key()).map(key -> new AbstractMap.SimpleImmutableEntry<>(one.get().group(2), key));
    }

    // The route's operation's collection and path field, if it updates or deletes one row, once the creates have run
    private Optional<Matcher> changesOne(final Route route) {
        if (tries == null || route.getOperation() == null) {
            return Optional.empty();
        }
        final Matcher one = CHANGES_ONE.matcher(route.getOperation().key());
        return one.matches() ? Optional.of(one) : Optional.empty();
    }

    // The field's value in a row the create made afresh, if the explorer knows the create and it made one
    private Optional<String> madeBy(final String create, final String field) throws IOException {
        final Optional<Operation> operation = operations().filter(each -> each.key().equals(create)).findFirst();
        if (!operation.isPresent() || StandInDatabases.beside(record).isEmpty()) {
            return Optional.empty();
        }
        final Next ended = ran(Collections.singletonList(operation.get())).get(create);
        return ended != null && ended.getStep() == Next.Step.MADE ? newestOf(ended.getText(), field)
                : Optional.empty();
    }

    private Stream<Operation> operations() {
        return routes.all().stream().map(Route::getOperation).filter(Objects::nonNull);
    }

    private Optional<String> newestOf(final String table, final String field) {
        try {
            return NewestRows.in(record, table, field);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        } catch (SQLException unread) {
            throw new RowsUnread(unread);
        }
    }

    // Whether the newest row a create made with none of these columns, table.column, now holds the value a read sent
    @Override
    public boolean holds(final List<String> columns, final String value) throws IOException {
        try {
            return NewestRows.give(record, columns, value);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    // How each create ended, run with a salt of its own, so the markers it sends differ from an earlier run's
    private Map<String, Next> ran(final List<Operation> creates) throws IOException {
        try {
            return CreatesRun.builder().creates(creates).record(record).sender(this::sent).today(LocalDate.now(clock))
                    .salt(Long.toString(clock.millis(), Character.MAX_RADIX) + runs++).start(start).paths(parents::of)
                    .faults(browser.serverFaults()).build().run();
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }
    private TrySent sent(final String route, final Map<String, String> body, final Sent request) throws IOException {
        final Map.Entry<Behaviour, Page> answered = tries.created(routeOf(route), body, request);
        made.add(answered.getKey());
        return TrySent.builder().status(answered.getValue().getStatus()).text(answered.getValue().getBody())
                .lines("").build();
    }

    private Route routeOf(final String key) throws IOException {
        return routes.all().stream()
                .filter(route -> route.getOperation() != null && route.getOperation().key().equals(key)).findFirst()
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT,
                        "airgap: the create %s is in the API document but not among the explorer's routes", key)));
    }
}
