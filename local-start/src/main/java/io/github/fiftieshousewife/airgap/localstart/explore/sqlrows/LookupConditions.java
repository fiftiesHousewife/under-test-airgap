package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Comparison;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.FixedCondition;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Join;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Reference;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The conditions a lookup that found no row put on the row it looked for, read from its SQL and the values bound to
 * it. The row's table is the one whose column was compared with the marker; each other column compared for equality
 * with a value, bound or written in the statement as true or false, or said to be NULL, is a condition, on the row or,
 * through a join, on a row it refers to. A column IN a list is held to the list's first value, which a row holding it
 * meets; NOT IN is no condition. A condition that a column is NULL holds null as its value.
 */
public final class LookupConditions {

    private static final Set<String> EQUAL = new HashSet<>(Arrays.asList("=", "in"));
    private final String sql;
    private final ReadStatement statement;
    private final Function<String, Set<String>> holding;
    private final Map<String, Map<String, String>> byTable = new LinkedHashMap<>();
    private Reference looked;

    // A lookup, with the tables of the schema that hold each column, by its plain name, for a column written alone
    LookupConditions(final String sql, final Function<String, Set<String>> holding) {
        this.sql = sql;
        this.statement = StatementReader.read(sql);
        this.holding = holding;
    }

    /**
     * @param sql the lookup's statement
     * @param values the values bound to it, by position from 1
     * @param marker the marker it looked up
     * @return the conditions, if the marker was compared with a column of a table the statement names
     */
    public static Optional<RowConditions> of(final String sql, final Map<Integer, String> values,
            final String marker) {
        return new LookupConditions(sql, ignored -> Collections.emptySet()).read(values, marker);
    }

    Optional<RowConditions> read(final Map<Integer, String> values, final String marker) {
        statement.getComparisons().forEach(each -> add(each, values.get(each.getPlaceholder() + 1), marker));
        StatementReader.fixedConditions(sql).forEach(this::fixed);
        return Optional.ofNullable(looked).map(column -> of(tableOf(column), plain(column.getColumn())));
    }

    private void add(final Comparison comparison, final String value, final String marker) {
        final String table = tableOf(comparison.getColumn());
        if (table == null || value == null || !EQUAL.contains(comparison.getHow())) {
            return;
        }
        if (value.equals(marker)) {
            looked = comparison.getColumn();
        } else {
            byTable.computeIfAbsent(table, ignored -> new LinkedHashMap<>()).put(plain(comparison.getColumn()
                    .getColumn()), value);
        }
    }

    private void fixed(final FixedCondition condition) {
        final String table = tableOf(condition.getColumn());
        if (table != null) {
            byTable.computeIfAbsent(table, ignored -> new LinkedHashMap<>()).put(plain(condition.getColumn()
                    .getColumn()), condition.getValue());
        }
    }

    private RowConditions of(final String table, final String column) {
        final List<JoinedRow> joined = new ArrayList<>();
        statement.getJoins().forEach(join -> joined(table, join, joined));
        return RowConditions.builder().table(table).lookedUpBy(column).own(byTable.getOrDefault(table,
                new HashMap<>())).joined(joined).build();
    }

    // A join between the row's table and another the lookup put conditions on
    private void joined(final String table, final Join join, final List<JoinedRow> joined) {
        final boolean leftIsRow = table.equals(tableOf(join.getLeft()));
        final Reference own = leftIsRow ? join.getLeft() : join.getRight();
        final Reference other = leftIsRow ? join.getRight() : join.getLeft();
        final String otherTable = tableOf(other);
        if (table.equals(tableOf(own)) && isConditioned(table, otherTable)) {
            joined.add(JoinedRow.builder().column(plain(own.getColumn())).table(otherTable)
                    .refersTo(plain(other.getColumn())).conditions(byTable.get(otherTable)).build());
        }
    }

    private boolean isConditioned(final String table, final String other) {
        return byTable.containsKey(other) && !table.equals(other);
    }

    private String tableOf(final Reference column) {
        if (column.getQualifier() != null) {
            final String table = statement.tableOf(column.getQualifier());
            return table == null ? null : plain(table);
        }
        if (statement.getTables().size() == 1) {
            return plain(statement.getTables().get(0));
        }
        final Set<String> holders = holding.apply(plain(column.getColumn()));
        final List<String> named = statement.getTables().stream().map(LookupConditions::plain).filter(holders::contains)
                .distinct().collect(Collectors.toList());
        return named.size() == 1 ? named.get(0) : null;
    }

    /** @param name a table or column as a statement names it @return the name lowercased, without quotes */
    public static String plain(final String name) {
        return name.replace("\"", "").replace("`", "").toLowerCase(Locale.ROOT);
    }
}
