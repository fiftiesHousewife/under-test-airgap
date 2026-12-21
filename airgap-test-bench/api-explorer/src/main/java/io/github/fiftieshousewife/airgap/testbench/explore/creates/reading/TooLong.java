package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values a try sent that were longer than the columns an INSERT wrote them to hold, read from an INSERT that
// failed so and the sizes the schema gives its columns: for a text column, each with the column's size, to be cut to
// it; for a number column, whose size is its digits, not its characters, each to be sent a plain number instead
final class TooLong {

    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern NUMBER_TYPE = Pattern.compile("DECIMAL|NUMERIC|INT|DOUBLE|REAL|FLOAT|NUMBER");
    private final Map<List<String>, Integer> sizes = new HashMap<>();
    private final Set<List<String>> numberColumns = new HashSet<>();

    TooLong(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns().stream().filter(column -> column.getSize() > 0).forEach(column -> {
            final List<String> pair = TryReading.pair(table.getName(), column.getName());
            sizes.put(pair, column.getSize());
            if (isNumber(column)) {
                numberColumns.add(pair);
            }
        }));
    }

    static boolean isNumber(final Column column) {
        return NUMBER_TYPE.matcher(String.valueOf(column.getType()).toUpperCase(Locale.ROOT)).find();
    }

    // Each traced value the failed INSERT wrote to a text column too small for it, with the column's size
    Map<String, Integer> of(final Ran ran, final Collection<String> traced) {
        final Map<String, Integer> tooLong = new LinkedHashMap<>();
        written(ran, traced).forEach((column, value) -> {
            if (!numberColumns.contains(column)) {
                tooLong.put(value, sizes.get(column));
            }
        });
        return tooLong;
    }

    // The traced numbers a statement bound that failed as a number was out of its column's range
    static List<String> outOfRange(final Ran ran, final Collection<String> traced) {
        return ran.isOutOfRange() ? MadeIn.bound(ran).values().stream().filter(traced::contains)
                .filter(value -> NUMBER.matcher(value).matches()).collect(Collectors.toList())
                : Collections.emptyList();
    }

    // Each traced value the failed INSERT wrote to a number column with too few digits for it
    List<String> numbers(final Ran ran, final Collection<String> traced) {
        return written(ran, traced).entrySet().stream().filter(each -> numberColumns.contains(each.getKey()))
                .map(Map.Entry::getValue).collect(Collectors.toList());
    }

    private Map<List<String>, String> written(final Ran ran, final Collection<String> traced) {
        final Map<List<String>, String> written = new LinkedHashMap<>();
        MadeIn.insertedIf(ran, ran.isTooLong()).forEach((column, value) -> {
            final Integer size = sizes.get(column);
            if (size != null && value.length() > size && traced.contains(value)) {
                written.put(column, value);
            }
        });
        return written;
    }
}
