package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The rows an INSERT referred to by a foreign key that weren't there, as lookups that found nothing: an application
// that saves a row naming another by its id, as a JPA provider does, reads nothing first, and only the database's
// failure shows the row was missing. Each is a marker the try sent, written to a foreign key's column.
final class MissingParents {

    private final Map<List<String>, ForeignKey> keys = new HashMap<>();

    MissingParents(final Collection<Table> tables) {
        tables.forEach(table -> table.getKeys().forEach(key -> keys.put(TryReading.pair(table.getName(),
                key.getColumn()), key)));
    }

    List<Lookup> of(final Ran ran, final Collection<String> markers) {
        return MadeIn.failedInsert(ran, ran.isKeyRefused()).entrySet().stream()
                .filter(column -> keys.containsKey(column.getKey()) && markers.contains(column.getValue()))
                .map(column -> missing(keys.get(column.getKey()), column.getValue())).collect(Collectors.toList());
    }

    private static Lookup missing(final ForeignKey key, final String marker) {
        return Lookup.builder().table(LookupConditions.plain(key.getRefersTo())).column(key.getReferredColumn())
                .value(marker).found(false).referred(true).conditions(RowConditions.builder()
                        .table(LookupConditions.plain(key.getRefersTo())).lookedUpBy(key.getReferredColumn())
                        .build()).build();
    }
}
