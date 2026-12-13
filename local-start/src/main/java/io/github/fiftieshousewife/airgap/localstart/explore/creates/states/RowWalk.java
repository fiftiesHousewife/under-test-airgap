package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import lombok.Builder;

// One row moved through its states by the commands on it, each sent once, in the document's order: a command that
// takes the row to a state it hasn't been in is kept; one that takes it back to a state it was in undid the command
// that led away from that state, which is sent again; one that fails changes nothing. The row's state is read from
// the stand-in after each command (see RowKeys#stateOf)
@Builder
final class RowWalk {

    private final String table;
    private final String key;
    private final List<RowCommand> commands;
    private final RowKeys rows;
    private final BiFunction<RowCommand, String, Integer> send;
    private final Set<String> tried = new HashSet<>();
    private final List<Map<String, String>> seen = new ArrayList<>();
    private final Map<Map<String, String>, RowCommand> ledTo = new HashMap<>();

    // Whether a command took the row to a state it hadn't been in
    boolean forward() throws SQLException {
        if (seen.isEmpty()) {
            seen.add(state());
        }
        for (final RowCommand command : commands) {
            if (tried.add(command.name()) && sentForward(command)) {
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

    private boolean sent(final RowCommand command) {
        return send.apply(command, key) / 100 == 2;
    }

    private Map<String, String> state() throws SQLException {
        return rows.stateOf(table, key);
    }
}
