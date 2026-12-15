package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// A table's columns as a lookup's conditions name them, in any case, and each condition as SQL the stand-in compares
final class TableColumns {

    private TableColumns() {
    }

    // The column's name as the table has it, or the name given if the table has no such column
    static String nameOf(final Table table, final String name) {
        return table.getColumns().stream().map(Column::getName)
                .filter(each -> String.CASE_INSENSITIVE_ORDER.compare(each, name) == 0)
                .findFirst().orElse(name);
    }

    // The column equal to the value: NULL where the value is null, and a BOOLEAN's value as true or false, since H2
    // compares a BOOLEAN with no text
    static Sql equal(final Table table, final String name, final String value) {
        final Sql column = Sql.name(nameOf(table, name));
        if (value == null) {
            return Sql.of("{} IS NULL", column);
        }
        return isBoolean(table, name) ? Sql.of("{} = CAST({} AS BOOLEAN)", column, Sql.text(value))
                : Sql.of("{} = {}", column, Sql.text(value));
    }

    // The column holding none of the values, compared as text; none if there are no values
    static Optional<Sql> notAmong(final Table table, final String name, final Set<String> values) {
        return values.isEmpty() ? Optional.empty() : Optional.of(Sql.of("CAST({} AS VARCHAR) NOT IN ({})",
                Sql.name(nameOf(table, name)), Sql.joined(", ", values.stream().sorted().map(Sql::text)
                .collect(Collectors.toList()))));
    }

    private static boolean isBoolean(final Table table, final String name) {
        final String named = nameOf(table, name);
        return table.getColumns().stream().anyMatch(column -> column.getName().equals(named)
                && String.CASE_INSENSITIVE_ORDER.compare(column.getType(), "BOOLEAN") == 0);
    }
}
