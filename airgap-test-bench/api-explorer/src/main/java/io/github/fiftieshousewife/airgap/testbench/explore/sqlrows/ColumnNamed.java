package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

// The column of a table a path field's value is in: the column of the field's name, as order_no for orderNo; else
// one named by the end of it, after the table's own name, as external_id for loanExternalId, but not a name as short
// as id; else, for a field that ends in id, the table's identity
final class ColumnNamed {

    private static final int SHORT_NAME = 3;

    private ColumnNamed() {
    }

    static Optional<String> of(final Table table, final String field) {
        final String plain = plain(field);
        final Predicate<String> same = name -> plain(name).equals(plain);
        final String owner = plain(table.getName());
        final Predicate<String> ending = name -> plain(name).length() > SHORT_NAME && plain.endsWith(plain(name))
                && namesTable(plain.substring(0, plain.length() - plain(name).length()), owner);
        final Optional<String> named = Stream.of(same, ending)
                .flatMap(match -> table.getColumns().stream().map(Column::getName).filter(match))
                .findFirst();
        return named.isPresent() || !plain.endsWith("id") ? named : table.getColumns().stream()
                .filter(Column::isIdentity).map(Column::getName).findFirst();
    }

    // Whether the start of a field's name is the table's own name, singular or plural, as loan for m_loan; not the
    // name of a table the column refers to, as loan for the charge_id of m_loan_charge
    private static boolean namesTable(final String start, final String table) {
        return !start.isEmpty() && (table.endsWith(start) || start.endsWith("s")
                && table.endsWith(start.substring(0, start.length() - 1)));
    }

    private static String plain(final String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }
}
