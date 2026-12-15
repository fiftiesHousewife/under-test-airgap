package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// The create of each table, learned from the table its INSERTs reached, the first to reach it kept. A create that
// ended needing a row before its INSERT ran, as one whose parent row it looked up first, isn't known yet: a table no
// create is known to make has the waiting creates whose tables aren't known run first, as one may make it, so a row
// is made through the API and not with SQL
final class TableOwners {

    private final Map<String, CreateRun> byTable = new HashMap<>();

    void learn(final CreateRun create) {
        if (!create.reached().isEmpty()) {
            byTable.putIfAbsent(create.reached(), create);
        }
    }

    CreateRun of(final String table) {
        return byTable.get(table);
    }

    // The row from the create found to make the table: each waiting create whose table isn't known is taken from the
    // waiting list and run in turn, until one turns out to make it; the row is looked for again if it made one, else
    // the asking create is blocked by it. None if no waiting create makes the table
    Optional<GivenRow> found(final String table, final List<CreateRun> waiting, final Function<CreateRun, Next> run) {
        Optional<GivenRow> found = Optional.empty();
        for (final CreateRun create : new ArrayList<>(waiting)) {
            if (!found.isPresent() && create.reached().isEmpty() && waiting.remove(create)) {
                found = rowOf(create, run.apply(create), table);
            }
        }
        return found;
    }

    private Optional<GivenRow> rowOf(final CreateRun create, final Next end, final String table) {
        return create.equals(byTable.get(table)) ? Optional.of(end.isMade() ? GivenRow.lookAgain()
                : GivenRow.ended(Next.blocked(create.name()))) : Optional.empty();
    }
}
