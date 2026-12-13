package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The values a try sent that were longer than the columns an INSERT wrote them to hold, each with the column's size,
// read from an INSERT that failed so and the sizes the schema gives its columns
final class TooLong {

    private final Map<List<String>, Integer> sizes = new HashMap<>();

    TooLong(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns().stream().filter(column -> column.getSize() > 0)
                .forEach(column -> sizes.put(TryReading.pair(table.getName(), column.getName()), column.getSize())));
    }

    // Each traced value the failed INSERT wrote to a column too small for it, with the column's size
    Map<String, Integer> of(final Ran ran, final Collection<String> traced) {
        final Map<String, Integer> tooLong = new LinkedHashMap<>();
        MadeIn.failedInsert(ran, ran.isTooLong()).forEach((column, value) -> {
            final Integer size = sizes.get(column);
            if (size != null && value.length() > size && traced.contains(value)) {
                tooLong.put(value, size);
            }
        });
        return tooLong;
    }
}
