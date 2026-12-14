package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The table each field sent a row's id took its row from, and the lookups it was sent another row for, so a row that
// passed one lookup of the id and failed a stricter one is replaced once for each lookup, as an application may check
// that a product exists by its id, then read it by its id and its type
final class ChosenRows {

    private final Map<String, String> tables = new HashMap<>();
    private final Map<String, Set<RowConditions>> replacedFor = new HashMap<>();

    void chose(final String field, final Lookup lookup) {
        tables.put(field, LookupConditions.plain(lookup.getTable()));
    }

    // The field in the row state sending the value the lookup missed, from the lookup's table, if it hasn't been
    // replaced for that lookup before
    Optional<String> replacing(final Lookup missed, final SentBody sent) {
        final String table = LookupConditions.plain(missed.getTable());
        return tables.entrySet().stream().filter(chosen -> chosen.getValue().equals(table))
                .map(Map.Entry::getKey).filter(field -> sent.states().isIn(field, SentBody.State.ROW))
                .filter(field -> missed.getValue().equals(sent.values().get(field))).findFirst()
                .filter(field -> missed.getConditions() != null && replacedFor
                        .computeIfAbsent(field, ignored -> new HashSet<>()).add(missed.getConditions()));
    }
}
