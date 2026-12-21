package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The keys of the rows made with SQL, by table and column, so a find leaves them out: each went to the field it was
// made for. An identity column a row was given a value in goes on above the column's highest value, so a row the
// application makes later doesn't take the same one
final class MadeKeys {

    private final RowQueries queries;
    private final Map<List<String>, Set<String>> made = new HashMap<>();

    MadeKeys(final RowQueries queries) {
        this.queries = queries;
    }

    void add(final Table table, final String column, final String key) {
        if (key != null) {
            made.computeIfAbsent(key(table, column), ignored -> new HashSet<>()).add(key);
        }
    }

    // The condition a row found must meet: its column's value none of the rows made hold
    Optional<Sql> notMade(final Table table, final String column) {
        final Set<String> keys = made.getOrDefault(key(table, column), new HashSet<>());
        return keys.isEmpty() ? Optional.empty() : Optional.of(Sql.of("{} NOT IN ({})", Sql.name(column),
                Sql.joined(", ", keys.stream().sorted().map(Sql::text).collect(Collectors.toList()))));
    }

    // The condition a row copied must meet: none of its columns holds the key of a row made with SQL
    Optional<Sql> notMadeIn(final Table table) {
        final List<Sql> each = table.getColumns().stream()
                .map(column -> notMade(table, column.getName()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
        return each.isEmpty() ? Optional.empty() : Optional.of(Sql.joined(" AND ", each));
    }

    void identityAbove(final Table table, final Set<String> given) throws SQLException {
        for (final Column each : table.getColumns()) {
            if (each.isIdentity() && given.contains(each.getName())) {
                final long next = Long.parseLong(queries.value(Sql.of("SELECT MAX({}) FROM {}",
                        Sql.name(each.getName()), Sql.name(table.getName()))).orElse("0")) + 1;
                queries.update(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}", Sql.name(table.getName()),
                        Sql.name(each.getName()), Sql.number(next)));
            }
        }
    }

    private static List<String> key(final Table table, final String column) {
        return Arrays.asList(table.getName().toLowerCase(Locale.ROOT), column.toLowerCase(Locale.ROOT));
    }
}
