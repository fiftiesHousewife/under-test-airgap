package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.CheckClauses;
import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The columns of an INSERT the database refused, by what the schema holds on them, as the SQL record holds the error's
// code and not its message. A NOT NULL failure: each NOT NULL column it bound a NULL to, which a field the try left
// out writes, as a JPA provider binds every column and one it was given no value for as NULL. A CHECK failure: each
// value it bound to a column a CHECK on it alone holds, with what the CHECK allows (see CheckClauses)
final class RefusedColumns {

    private final Set<List<String>> notNull = new HashSet<>();
    private final Map<List<String>, Declared> checked = new HashMap<>();

    RefusedColumns(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns().forEach(column -> add(table.getName(), column)));
    }

    // Each NOT NULL column a refused INSERT bound a NULL to, as table.column
    Set<String> nulls(final Ran ran) {
        final Set<Integer> nulls = ran.getBound().stream().filter(each -> each.getText() == null)
                .map(each -> each.getPosition()).collect(Collectors.toSet());
        return columns(ran, ran.isNullRefused()).entrySet().stream().filter(each -> nulls.contains(each.getValue()))
                .map(Map.Entry::getKey).filter(notNull::contains).map(pair -> String.join(".", pair))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // What the CHECK on each column a refused INSERT bound a value to allows, by the value bound
    Map<String, Declared> checks(final Ran ran) {
        final Map<Integer, String> bound = MadeIn.bound(ran);
        final Map<String, Declared> found = new LinkedHashMap<>();
        columns(ran, ran.isCheckBroken()).forEach((column, position) -> Optional.ofNullable(checked.get(column))
                .ifPresent(declared -> Optional.ofNullable(bound.get(position))
                        .ifPresent(value -> found.put(value, declared))));
        return found;
    }

    private void add(final String table, final Column column) {
        if (!column.isNullable() && !column.isIdentity()) {
            notNull.add(TryReading.pair(table, column.getName()));
        }
        CheckClauses.of(column.getCheck()).ifPresent(declared -> checked.put(TryReading.pair(table,
                column.getName()), declared));
    }

    // Each column the INSERT wrote, if it was refused so, with the position of the value it bound there
    private static Map<List<String>, Integer> columns(final Ran ran, final boolean refused) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        final Map<List<String>, Integer> columns = new LinkedHashMap<>();
        if (refused && MadeIn.isInsert(read)) {
            read.getComparisons().forEach(each -> columns.put(TryReading.pair(read.getTables().get(0),
                    each.getColumn().getColumn()), each.getPlaceholder() + 1));
        }
        return columns;
    }
}
