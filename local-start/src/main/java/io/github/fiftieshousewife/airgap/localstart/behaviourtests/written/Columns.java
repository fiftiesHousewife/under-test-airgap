package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;

// A row's columns, in order, some of whose values may be null, which Collectors.toMap can't hold
final class Columns {

    private Columns() {
    }

    static Map<String, String> where(final Map<String, String> columns, final BiPredicate<String, String> kept) {
        return columns.entrySet().stream().filter(column -> kept.test(column.getKey(), column.getValue()))
                .collect(LinkedHashMap::new, (all, column) -> all.put(column.getKey(), column.getValue()),
                        Map::putAll);
    }
}
