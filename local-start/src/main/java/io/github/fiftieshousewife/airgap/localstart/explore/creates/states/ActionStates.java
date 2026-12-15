package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Puts a row a failed try read because of its body (see BodyReads) in the state the try needs through the
 * application's own requests, before any SQL does (see GuardStates): the document's actions on the rows of the create
 * that made the row (see RowActions), sent until one takes the row to a state it hasn't been in, and the try sent
 * again (see RowWalk). A row at a dead end, or that no action moves, is replaced: the action that led there is left
 * out on that create's rows from then on, the create is sent again for a fresh row, and the try sends the fresh row's
 * value in place of the old one's (see MadeRows), at most {@link #MOST_FRESH_ROWS} times a create. A failure about
 * the body moves no row: a 400, or a server error naming a field sent or met after a lookup of a marker sent found no
 * row.
 */
@Builder
public final class ActionStates implements Predicate<TryOutcome> {

    public static final int MOST_FRESH_ROWS = 3;
    private static final int BAD_REQUEST = 400;
    private final RowActions actions;
    private final RowKeys rows;
    private final BiPredicate<RowAction, String> act;
    private final Runnable passOver;
    @Builder.Default
    private final MadeRows made = new MadeRows();
    private final Map<String, RowWalk> walks = new HashMap<>();
    private final Map<String, Set<String>> deadEnds = new HashMap<>();
    private final BodyReads bodyReads = new BodyReads();

    @Override
    public boolean test(final TryOutcome outcome) {
        final List<Lookup> reads = bodyReads.of(outcome);
        return outcome.getStatus() / 100 != 2 && !isAboutTheBody(outcome)
                && reads.stream().anyMatch(read -> moved(read, outcome.getBody()));
    }

    // A 400, or a server error about a value sent, is about the body, not a row's state
    private static boolean isAboutTheBody(final TryOutcome outcome) {
        return outcome.getStatus() == BAD_REQUEST || outcome.getStatus() / 100 == 5 && isAboutAValueSent(outcome);
    }

    // A server error whose text names a field the try sent, or met after a lookup of a marker it sent found no row, as
    // an application that used what the lookup found unchecked fails
    private static boolean isAboutAValueSent(final TryOutcome outcome) {
        final Lookup last = outcome.lastLookupBeforeServerError();
        return last != null && !last.isFound()
                || !FailureText.named(outcome.getText(), outcome.getBody().keySet()).isEmpty();
    }

    // Whether an action moved the row the lookup read, or a fresh row stands in for it; an unreadable row stays
    private boolean moved(final Lookup read, final Map<String, String> body) {
        final String create = made.createOf(read.getTable());
        if (!actions.has(create)) {
            return false;
        }
        try {
            final Optional<String> key = rows.keyOf(read.getTable(), read.getColumn(), read.getValue());
            if (!key.isPresent()) {
                return false;
            }
            final RowWalk walk = walkOf(read.getTable(), create, key.get());
            return walk.forward() || fresh(read, sending(body, read.getValue()), walk.ledHere());
        } catch (SQLException unread) {
            return false;
        }
    }

    /**
     * Moves the newest row of the lookup's table through the actions on the rows of the create that made it, until a
     * row meets the lookup, before one is made with SQL.
     *
     * @param lookup a lookup that found no row, in a table a create made rows in
     * @param meets the id of a row that meets the lookup, if one does
     * @return whether an action moved the row so that one meets it
     */
    public boolean meeting(final Lookup lookup, final Function<Lookup, Optional<String>> meets) {
        final String create = made.createOf(lookup.getTable());
        try {
            final Optional<String> key = rows.newestKey(lookup.getTable());
            return actions.has(create) && key.isPresent()
                    && walkedUntil(walkOf(lookup.getTable(), create, key.get()), lookup, meets);
        } catch (SQLException unread) {
            return false;
        }
    }

    private static boolean walkedUntil(final RowWalk walk, final Lookup lookup,
            final Function<Lookup, Optional<String>> meets) throws SQLException {
        boolean met = false;
        while (!met && walk.forward()) {
            met = meets.apply(lookup).isPresent();
        }
        return met;
    }

    private RowWalk walkOf(final String table, final String create, final String key) {
        return walks.computeIfAbsent(table + " " + key, ignored -> {
            final Set<String> left = deadEnds.getOrDefault(create, Collections.emptySet());
            return RowWalk.builder().table(table).key(key).rows(rows).act(act)
                    .actions(actions.on(create, key).stream().filter(action -> !left.contains(action.name()))
                            .collect(Collectors.toList())).build();
        });
    }

    // Whether a fresh row stands in for the one the lookup read, which the action given led to a dead end, or which
    // was at one before any action moved it, as a row an earlier run left; only where one field sent the row's value
    private boolean fresh(final Lookup read, final Optional<String> field, final Optional<RowAction> led)
            throws SQLException {
        final String create = made.createOf(read.getTable());
        final Set<String> left = deadEnds.computeIfAbsent(create, ignored -> new HashSet<>());
        if (!field.isPresent() || left.size() >= MOST_FRESH_ROWS) {
            return false;
        }
        final Set<String> before = rows.values(read.getTable(), read.getColumn());
        if (made.another(create) / 100 != 2) {
            return false;
        }
        passOver.run();
        final Set<String> added = new HashSet<>(rows.values(read.getTable(), read.getColumn()));
        added.removeAll(before);
        if (added.size() != 1) {
            return false;
        }
        left.add(led.map(RowAction::name).orElse(read.getTable() + " " + read.getValue()));
        made.point(field.get(), read.getValue(), added.iterator().next());
        return true;
    }

    private static Optional<String> sending(final Map<String, String> body, final String value) {
        final List<String> fields = body.entrySet().stream().filter(sent -> value.equals(sent.getValue()))
                .map(Map.Entry::getKey).collect(Collectors.toList());
        return fields.size() == 1 ? Optional.of(fields.get(0)) : Optional.empty();
    }
}
