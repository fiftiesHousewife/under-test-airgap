package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The order the explorer makes rows in, from the stand-in's foreign keys. A table whose keys refer to no other table
 * is at level 0, and any other table one level above the highest table its keys refer to. A key to its own table is
 * left out. Where keys make a cycle, the explorer breaks the cycle at one of its keys, a nullable one if the cycle has
 * one, so a row can be made with that key left NULL; the keys broken are kept, for the console.
 */
public final class TableLevels {

    private final Map<String, Integer> levels = new HashMap<>();
    private final List<ForeignKey> cut = new ArrayList<>();
    private final List<ForeignKey> open;

    private TableLevels(final Collection<String> tables, final Collection<ForeignKey> keys) {
        this.open = keys.stream().filter(key -> !key.getTable().equals(key.getRefersTo()))
                .filter(key -> tables.contains(key.getTable()) && tables.contains(key.getRefersTo()))
                .collect(Collectors.toList());
    }

    /**
     * @param tables the stand-in's tables
     * @param keys their foreign keys
     * @return each table's level
     */
    public static TableLevels of(final Collection<String> tables, final Collection<ForeignKey> keys) {
        final TableLevels order = new TableLevels(tables, keys);
        while (order.levels.size() < tables.size()) {
            if (!order.placeReady(tables)) {
                final ForeignKey key = order.keyInACycle();
                order.open.remove(key);
                order.cut.add(key);
            }
        }
        return order;
    }

    /**
     * @param catalog the stand-in's tables
     * @return each table's level by its name in any case, as an INSERT may give it, the highest int for one that isn't
     *     a table of the catalog
     */
    public static ToIntFunction<String> anyCase(final Catalog catalog) {
        final TableLevels levels = of(catalog.names(), catalog.foreignKeys());
        final Map<String, String> names = catalog.names().stream().collect(Collectors.toMap(
                name -> name.toLowerCase(Locale.ROOT), name -> name, (first, ignored) -> first));
        return table -> levels.levelOf(names.getOrDefault(table.toLowerCase(Locale.ROOT), table));
    }

    /**
     * @param table a table of the stand-in
     * @return its level, or the highest int for a table that isn't one
     */
    public int levelOf(final String table) {
        return levels.getOrDefault(table, Integer.MAX_VALUE);
    }

    /** @return how many levels the tables are in */
    public int count() {
        return levels.values().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
    }

    /** @return the keys the explorer broke cycles at */
    public List<ForeignKey> broken() {
        return Collections.unmodifiableList(cut);
    }

    // Gives a level to each table whose keys refer only to tables with one; whether any table got one
    private boolean placeReady(final Collection<String> tables) {
        final Map<String, Integer> placed = new HashMap<>();
        tables.stream().filter(table -> !levels.containsKey(table))
                .forEach(table -> levelFor(table).ifPresent(level -> placed.put(table, level)));
        levels.putAll(placed);
        return !placed.isEmpty();
    }

    // One above the highest table the table's keys refer to; none while one of those has no level yet
    private OptionalInt levelFor(final String table) {
        int highest = -1;
        for (final ForeignKey key : open) {
            final Integer referred = key.getTable().equals(table) ? levels.get(key.getRefersTo()) : Integer.valueOf(-1);
            if (referred == null) {
                return OptionalInt.empty();
            }
            highest = Math.max(highest, referred);
        }
        return OptionalInt.of(highest + 1);
    }

    // A key on a cycle among the tables without a level: a nullable one first, then the first by name
    private ForeignKey keyInACycle() {
        return open.stream().filter(key -> !levels.containsKey(key.getTable()) && reaches(key.getRefersTo(),
                key.getTable())).min(Comparator.comparing((ForeignKey key) -> !key.isNullable())
                .thenComparing(ForeignKey::toString))
                .orElseThrow(() -> new IllegalStateException("tables wait on each other with no cycle among them"));
    }

    // Whether the keys among tables without a level lead from one table to the other
    private boolean reaches(final String from, final String to) {
        final Set<String> seen = new HashSet<>();
        final Deque<String> next = new ArrayDeque<>(Collections.singleton(from));
        while (!next.isEmpty()) {
            final String table = next.pop();
            if (table.equals(to)) {
                return true;
            }
            open.stream().filter(key -> key.getTable().equals(table) && !levels.containsKey(key.getRefersTo()))
                    .map(ForeignKey::getRefersTo).filter(seen::add).forEach(next::push);
        }
        return false;
    }
}
