package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The table each field sent a row's id took its row from, and the lookups it asked a row for, so a row that passed one
// lookup of the id and failed a stricter one is replaced by a row that meets it whenever one does, and a row is asked
// for once for each lookup, as an application may check that a product exists by its id, then read it by its id and
// its type
final class ChosenRows {

    private final Map<String, String> tables = new HashMap<>();
    private final Map<String, Set<RowConditions>> askedFor = new HashMap<>();

    void chose(final String field, final Lookup lookup) {
        tables.put(field, LookupConditions.plain(lookup.getTable()));
    }

    // The field in the row state sending the value the lookup missed, from the lookup's table
    Optional<String> replacing(final Lookup missed, final SentBody sent) {
        final String table = LookupConditions.plain(missed.getTable());
        return tables.entrySet().stream().filter(chosen -> chosen.getValue().equals(table))
                .map(Map.Entry::getKey).filter(field -> sent.states().isIn(field, SentBody.State.ROW))
                .filter(field -> missed.getValue().equals(sent.values().get(field))).findFirst()
                .filter(ignored -> missed.getConditions() != null);
    }

    // Whether the field hasn't asked a row for the lookup before
    boolean firstAsk(final String field, final Lookup missed) {
        return askedFor.computeIfAbsent(field, ignored -> new HashSet<>()).add(missed.getConditions());
    }
}
