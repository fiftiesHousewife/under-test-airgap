package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Puts a row a failed try read in the state the try needs through the application's own requests, before any SQL
 * does (see GuardStates): the commands the API document has on the rows of the create that made the row (see
 * RowCommands), sent until one takes the row to a state it hasn't been in, and the try sent again (see RowWalk). A row
 * left at a dead end is replaced: the command that led there is left out on that create's rows from then on, the
 * create is sent again for a fresh row, and the try sends the fresh row's value in place of the old one's (see
 * MadeRows), at most {@link #MOST_FRESH_ROWS} times a create. A row no command moves from the state it was found in is
 * replaced the same way.
 */
@Builder
public final class CommandStates implements Predicate<TryOutcome> {

    public static final int MOST_FRESH_ROWS = 3;
    private final RowCommands commands;
    private final RowKeys rows;
    private final BiFunction<RowCommand, String, Integer> send;
    private final Runnable passOver;
    @Builder.Default
    private final MadeRows made = new MadeRows();
    private final Map<String, RowWalk> walks = new HashMap<>();
    private final Map<String, Set<String>> deadEnds = new HashMap<>();

    @Override
    public boolean test(final TryOutcome outcome) {
        return outcome.getStatus() / 100 != 2 && outcome.getReads().stream().anyMatch(this::moved);
    }

    // Whether a command moved the row the lookup read, or a fresh row stands in for it; a row that can't be read is
    // left as it is
    private boolean moved(final Lookup read) {
        final String create = made.createOf(read.getTable());
        if (!commands.has(create)) {
            return false;
        }
        try {
            final Optional<String> key = rows.keyOf(read.getTable(), read.getColumn(), read.getValue());
            if (!key.isPresent()) {
                return false;
            }
            final RowWalk walk = walks.computeIfAbsent(read.getTable() + " " + key.get(), ignored -> walkOf(read,
                    create, key.get()));
            return walk.forward() || fresh(read, create, walk.ledHere());
        } catch (SQLException unread) {
            return false;
        }
    }

    private RowWalk walkOf(final Lookup read, final String create, final String key) {
        final Set<String> left = deadEnds.getOrDefault(create, Collections.emptySet());
        return RowWalk.builder().table(read.getTable()).key(key).rows(rows).send(send)
                .commands(commands.on(create, key).stream().filter(command -> !left.contains(command.name()))
                        .collect(Collectors.toList())).build();
    }

    // Whether a fresh row stands in for the one the lookup read, which the command given led to a dead end, or which
    // was at one before any command moved it, as a row an earlier run left
    private boolean fresh(final Lookup read, final String create, final Optional<RowCommand> led)
            throws SQLException {
        final Set<String> left = deadEnds.computeIfAbsent(create, ignored -> new HashSet<>());
        if (left.size() >= MOST_FRESH_ROWS || made.another(create) / 100 != 2) {
            return false;
        }
        left.add(led.map(RowCommand::name).orElse(read.getTable() + " " + read.getValue()));
        passOver.run();
        final Optional<String> value = rows.newestValue(read.getTable(), read.getColumn())
                .filter(newest -> !newest.equals(read.getValue()));
        value.ifPresent(newest -> made.point(read.getValue(), newest));
        return value.isPresent();
    }
}
