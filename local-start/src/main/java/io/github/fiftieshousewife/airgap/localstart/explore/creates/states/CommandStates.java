package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import lombok.Builder;
import lombok.Getter;

/**
 * Puts a row a failed try read in the state the try needs through the application's own requests, before any SQL
 * does (see GuardStates): the commands the API document has on the rows of the create that made the row (see
 * RowCommands), sent until one takes the row to a state it hasn't been in, and the try sent again (see RowWalk). The
 * create that made a row's table is the one whose try made a row in it, as each create notes in the map this holds.
 */
@Builder
public final class CommandStates implements Predicate<TryOutcome> {

    private final RowCommands commands;
    private final RowKeys rows;
    private final BiFunction<RowCommand, String, Integer> send;
    @Getter
    private final Map<String, String> madeTables = new HashMap<>();
    private final Map<String, RowWalk> walks = new HashMap<>();

    @Override
    public boolean test(final TryOutcome outcome) {
        return outcome.getStatus() / 100 != 2 && outcome.getReads().stream().anyMatch(this::moved);
    }

    // Whether a command moved the row the lookup read; a row that can't be read is left as it is
    private boolean moved(final Lookup read) {
        final List<RowCommand> on = commands.on(madeTables.getOrDefault(read.getTable().toLowerCase(Locale.ROOT), ""));
        if (on.isEmpty()) {
            return false;
        }
        try {
            final Optional<String> key = rows.keyOf(read.getTable(), read.getColumn(), read.getValue());
            return key.isPresent() && walks.computeIfAbsent(read.getTable() + " " + key.get(), ignored -> RowWalk
                    .builder().table(read.getTable()).key(key.get()).commands(on).rows(rows).send(send).build())
                    .forward();
        } catch (SQLException unread) {
            return false;
        }
    }
}
