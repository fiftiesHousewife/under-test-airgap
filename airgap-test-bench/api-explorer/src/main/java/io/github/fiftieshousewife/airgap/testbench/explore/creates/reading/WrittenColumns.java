package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.CheckClauses;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.StatementReader;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The columns each INSERT a try ran wrote, by what the schema holds on them, as the SQL record holds a refusal's code
// and not its message. For every INSERT: what the schema holds on the column each value was bound to, the values a
// CHECK on that column alone allows (see CheckClauses) and the most characters a text column takes, by the value
// bound. For an INSERT a NOT NULL refused: each NOT NULL column it bound a NULL to, which a field the try left out
// writes, as a JPA provider binds every column and one it was given no value for as NULL
final class WrittenColumns {

    private static final Pattern TEXT_TYPE = Pattern.compile("CHAR|TEXT|CLOB|STRING");

    private final Set<List<String>> notNull = new HashSet<>();
    private final Map<List<String>, Declared> constrained = new HashMap<>();

    WrittenColumns(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns().forEach(column -> add(table.getName(), column)));
    }

    // Each NOT NULL column a refused INSERT bound a NULL to, as table.column
    Set<String> nulls(final Ran ran) {
        final Set<Integer> nulls = ran.getBound().stream()
                .filter(each -> each.getText() == null)
                .map(each -> each.getPosition())
                .collect(Collectors.toSet());
        return ran.isNullRefused() ? columns(ran).entrySet().stream()
                .filter(each -> nulls.contains(each.getValue()))
                .map(Map.Entry::getKey)
                .filter(notNull::contains)
                .map(pair -> String.join(".", pair))
                .collect(Collectors.toCollection(LinkedHashSet::new)) : Collections.emptySet();
    }

    // What the schema holds on the column each value an INSERT bound was written to, by the value bound
    Map<String, Declared> constraints(final Ran ran) {
        final Map<Integer, String> bound = MadeIn.bound(ran);
        final Map<String, Declared> found = new LinkedHashMap<>();
        columns(ran).forEach((column, position) -> Optional.ofNullable(constrained.get(column))
                .ifPresent(declared -> Optional.ofNullable(bound.get(position))
                        .ifPresent(value -> found.put(value, declared))));
        return found;
    }

    private void add(final String table, final Column column) {
        final List<String> pair = TryReading.pair(table, column.getName());
        if (!column.isNullable() && !column.isIdentity()) {
            notNull.add(pair);
        }
        final Declared both = CheckClauses.of(column.getCheck()).orElse(Declared.none()).and(sized(column));
        if (!both.getLimits().isEmpty() || !both.getAllowed().isEmpty()) {
            constrained.put(pair, both);
        }
    }

    // The most characters a text column takes; the least and greatest number a number column holds (see
    // ColumnBounds). A boolean's size is no length
    private static Declared sized(final Column column) {
        return column.getSize() > 0 && isText(column)
                ? new Declared(false, Collections.singletonMap("maxLength", String.valueOf(column.getSize())),
                        Collections.emptyList())
                : ColumnBounds.of(column);
    }

    private static boolean isText(final Column column) {
        return TEXT_TYPE.matcher(String.valueOf(column.getType()).toUpperCase(Locale.ROOT)).find();
    }

    // Each column an INSERT wrote, with the position of the value it bound there
    private static Map<List<String>, Integer> columns(final Ran ran) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        final Map<List<String>, Integer> columns = new LinkedHashMap<>();
        if (MadeIn.isInsert(read)) {
            read.getComparisons().forEach(each -> columns.put(TryReading.pair(read.getTables().get(0),
                    each.getColumn().getColumn()), each.getPlaceholder() + 1));
        }
        return columns;
    }
}
