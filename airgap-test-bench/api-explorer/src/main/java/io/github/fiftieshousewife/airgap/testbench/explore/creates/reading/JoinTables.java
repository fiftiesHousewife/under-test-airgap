package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Got;
import io.github.fiftieshousewife.airgap.testbench.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.JoinRead;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Table;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The tables that relate two others' rows, as a group's members relate groups and clients: each has a foreign key to
// two tables or more, and at most one column, its own id, that no key holds. A lookup by one of its keys whose rows
// were all read is a JoinRead, with the values the rows held in each other key's column
final class JoinTables {

    private final Map<String, Map<String, ForeignKey>> keys = new HashMap<>();

    JoinTables(final Collection<Table> tables) {
        tables.stream().filter(JoinTables::isJoin).forEach(table -> keys.put(LookupConditions.plain(table.getName()),
                table.getKeys().stream().collect(Collectors.toMap(key -> LookupConditions.plain(key.getColumn()),
                        key -> key, (first, ignored) -> first, LinkedHashMap::new))));
    }

    private static boolean isJoin(final Table table) {
        final List<String> keyed = table.getKeys().stream().map(key -> LookupConditions.plain(key.getColumn()))
                .collect(Collectors.toList());
        final long unkeyed = table.getColumns().stream()
                .filter(column -> !keyed.contains(LookupConditions.plain(column.getName())))
                .count();
        return unkeyed <= 1 && table.getKeys().stream().map(key -> LookupConditions.plain(key.getRefersTo()))
                .distinct().count() >= 2;
    }

    List<JoinRead> of(final List<Lookup> lookups, final Got got) {
        return got.isWhole() ? lookups.stream().map(lookup -> read(lookup, got)).filter(Optional::isPresent)
                .map(Optional::get).collect(Collectors.toList()) : Collections.emptyList();
    }

    private Optional<JoinRead> read(final Lookup lookup, final Got got) {
        final Map<String, ForeignKey> table = keys.get(LookupConditions.plain(lookup.getTable()));
        final ForeignKey key = table == null ? null : table.get(LookupConditions.plain(lookup.getColumn()));
        if (key == null) {
            return Optional.empty();
        }
        final Map<String, String> others = new LinkedHashMap<>();
        table.forEach((column, other) -> {
            if (!other.equals(key)) {
                others.put(column, referred(other));
            }
        });
        final Map<String, Set<String>> held = new LinkedHashMap<>();
        others.forEach((column, target) -> heldIn(got, column, target).ifPresent(values -> held.put(column, values)));
        return Optional.of(JoinRead.builder().table(LookupConditions.plain(lookup.getTable()))
                .column(LookupConditions.plain(lookup.getColumn())).refersTo(referred(key)).value(lookup.getValue())
                .others(others).held(held).build());
    }

    // The values the rows held in a key's column, or in the column it refers to, as a join shows the other row's id:
    // known if every row read showed one, none if no row was read, else unknown, as a count or a cut-off read is
    private static Optional<Set<String>> heldIn(final Got got, final String column, final String target) {
        if (got.getRows() == 0) {
            return Optional.of(Collections.emptySet());
        }
        final List<String> values = got.getValues() == null ? Collections.<String>emptyList() : got.getValues()
                .stream()
                .filter(value -> isOf(LookupConditions.plain(value.getColumn()), column, target))
                .map(ReadValue::getText)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        return values.size() < got.getRows() ? Optional.empty() : Optional.of(new HashSet<>(values));
    }

    private static boolean isOf(final String read, final String column, final String target) {
        return read.equals(target) || read.equals(column) || read.endsWith("." + column);
    }

    private static String referred(final ForeignKey key) {
        return LookupConditions.plain(key.getRefersTo()) + "." + LookupConditions.plain(key.getReferredColumn());
    }
}
