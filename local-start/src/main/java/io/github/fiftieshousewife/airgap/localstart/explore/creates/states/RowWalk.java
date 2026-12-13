package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import lombok.Builder;

// One row moved through its states by the commands on it, each sent once in each state the row reaches, in the
// document's order, so one that fails before another moves the row is sent again after: a command that takes the row
// to a state it hasn't been in is kept; one that takes it back to a state it was in undid the command that led away
// from that state, which is sent again; one that fails, or leaves the row as it was, changes nothing. The row's state
// is read from the stand-in before each command (see RowKeys#stateOf), so an undo that failed leaves the walk where
// the row is. A row in a state no command moves it on from is at a dead end, which the command that led there led to.
// A row that keeps reaching new states stops once it has been in one more than there are commands
@Builder
final class RowWalk {

    private final String table;
    private final String key;
    private final List<RowCommand> commands;
    private final RowKeys rows;
    private final BiFunction<RowCommand, String, Integer> send;
    private final Map<Map<String, String>, Set<String>> tried = new HashMap<>();
    private final List<Map<String, String>> seen = new ArrayList<>();
    private final Map<Map<String, String>, RowCommand> ledTo = new HashMap<>();

    // Whether a command took the row to a state it hadn't been in
    boolean forward() throws SQLException {
        if (seen.isEmpty()) {
            seen.add(state());
        }
        for (final RowCommand command : commands) {
            if (untried(command) && sentForward(command)) {
                return true;
            }
        }
        return false;
    }

    private boolean sentForward(final RowCommand command) throws SQLException {
        final Map<String, String> before = state();
        if (!sent(command)) {
            return false;
        }
        final Map<String, String> after = state();
        if (after.equals(before)) {
            return false;
        }
        if (seen.contains(after)) {
            final RowCommand undone = ledTo.get(before);
            if (undone != null) {
                sent(undone);
            }
            return false;
        }
        seen.add(after);
        ledTo.put(after, command);
        return true;
    }

    // The command that led the row to its state, if a command moved it from its first; once no command moves it on,
    // the one that led it to the dead end
    Optional<RowCommand> ledHere() throws SQLException {
        return Optional.ofNullable(ledTo.get(state()));
    }

    // Whether the command wasn't sent in the row's state, which is marked sent now, while the walk may go on
    private boolean untried(final RowCommand command) throws SQLException {
        return seen.size() <= commands.size()
                && tried.computeIfAbsent(state(), ignored -> new HashSet<>()).add(command.name());
    }

    private boolean sent(final RowCommand command) {
        return send.apply(command, key) / 100 == 2;
    }

    private Map<String, String> state() throws SQLException {
        return rows.stateOf(table, key);
    }
}
