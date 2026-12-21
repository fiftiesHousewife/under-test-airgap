package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SqlNames;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads the conditions a lookup put on the row it looked for (see LookupConditions), with the stand-in's schema: a
 * column a lookup over several tables writes without its table, as a correlated subquery's
 * {@code registered_table_name = ?} is, belongs to the one of those tables that holds a column of that name.
 */
public final class Lookups {

    private final Map<String, Set<String>> holding = new HashMap<>();

    /** @param tables the stand-in schema's tables */
    public Lookups(final Collection<Table> tables) {
        tables.forEach(table -> table.getColumns()
                .forEach(column -> holding.computeIfAbsent(SqlNames.plain(column.getName()), ignored -> new HashSet<>())
                        .add(SqlNames.plain(table.getName()))));
    }

    /**
     * @param sql the lookup's statement
     * @param values the values bound to it, by position from 1
     * @param marker the marker it looked up
     * @return the conditions, if the marker was compared with a column of a table the statement names
     */
    public Optional<RowConditions> of(final String sql, final Map<Integer, String> values, final String marker) {
        return new LookupConditions(sql, column -> holding.getOrDefault(column, Collections.emptySet()))
                .read(values, marker);
    }
}
