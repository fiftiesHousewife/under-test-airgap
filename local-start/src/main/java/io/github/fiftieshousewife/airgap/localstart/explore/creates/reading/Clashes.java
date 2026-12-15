package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The values a try sent that a database already held where they must be unique, read from an INSERT that broke a
// unique key and the columns the schema's unique keys hold
final class Clashes {

    private final Set<List<String>> unique = new HashSet<>();

    Clashes(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns().stream().filter(Column::isInUniqueKey)
                .forEach(column -> unique.add(TryReading.pair(table.getName(), column.getName()))));
    }

    // Whether a unique key holds the column, alone or with others, given as its table and name
    boolean isUnique(final List<String> column) {
        return unique.contains(column);
    }

    // The traced values an INSERT that broke a unique key wrote to a column a unique key holds, alone or with others,
    // or a marker within what it wrote
    List<String> of(final Ran ran, final Collection<String> traced) {
        return MadeIn.insertedIf(ran, ran.isUniqueKeyBroken()).entrySet().stream()
                .filter(column -> unique.contains(column.getKey())).map(Map.Entry::getValue)
                .flatMap(written -> traced.stream().filter(value -> isIn(value, written))).distinct()
                .collect(Collectors.toList());
    }

    // Whether a traced value is the value written, or a marker within it, as a name built from two fields holds both
    private static boolean isIn(final String value, final String written) {
        return value != null && (value.equals(written) || UniqueValueMarkers.isMarker(value)
                && written.contains(value));
    }
}
