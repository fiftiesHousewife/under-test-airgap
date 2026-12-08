package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Comparison;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Reference;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// The column each of a statement's placeholders is compared with or written to, by its position as bound, from 1,
// read once a statement by the schema inference's reader. A column named with no table is in the statement's only
// table; with several tables, its table is left empty.
final class PlaceholderColumns {

    private final Map<String, Map<Integer, Column>> known = new HashMap<>();
    private final Map<String, List<String>> tables = new HashMap<>();

    Optional<Column> of(final String sql, final int position) {
        return Optional.ofNullable(known.computeIfAbsent(sql, PlaceholderColumns::read).get(position));
    }

    // The table the statement writes, if it writes one: the first it names
    Optional<String> written(final String sql) {
        final List<String> named = tables.computeIfAbsent(sql, PlaceholderColumns::named);
        return named.isEmpty() || "select".equals(named.get(0)) ? Optional.empty() : Optional.of(named.get(1));
    }

    // A query that found no row: the columns the run compared, in the table of the first, or the first it names
    EmptyLookup lookup(final Ran ran, final List<String> fields) {
        final List<String> compared = ran.getBound().stream().map(each -> of(ran.getSql(), each.getPosition()))
                .filter(Optional::isPresent).map(column -> column.get().getName()).distinct()
                .collect(Collectors.toList());
        final List<String> named = tables.computeIfAbsent(ran.getSql(), PlaceholderColumns::named);
        final String table = compared.stream().map(column -> column.substring(0, column.lastIndexOf('.')))
                .filter(each -> !each.isEmpty()).findFirst().orElse(named.size() > 1 ? named.get(1) : "");
        return new EmptyLookup(table, compared, fields.stream().distinct().collect(Collectors.toList()));
    }

    // The statement's kind, then the tables it names
    private static List<String> named(final String sql) {
        final ReadStatement read = StatementReader.read(sql);
        final List<String> named = new ArrayList<>();
        named.add(read.getKind());
        read.getTables().forEach(table -> named.add(plain(table)));
        return named.size() > 1 ? named : new ArrayList<>();
    }

    private static Map<Integer, Column> read(final String sql) {
        final ReadStatement read = StatementReader.read(sql);
        final Map<Integer, Column> columns = new HashMap<>();
        for (final Comparison each : read.getComparisons()) {
            columns.put(each.getPlaceholder() + 1,
                    new Column(tableOf(read, each.getColumn()) + "." + plain(each.getColumn().getColumn()),
                            each.getHow(), read.getKind()));
        }
        return columns;
    }

    private static String tableOf(final ReadStatement read, final Reference column) {
        final List<String> tables = read.getTables();
        final String table = column.getQualifier() == null ? null : read.tableOf(column.getQualifier());
        if (table != null) {
            return plain(table);
        }
        return tables.size() == 1 ? plain(tables.get(0)) : "";
    }

    // Lower case, without quotes
    static String plain(final String name) {
        return name.replace("\"", "").replace("`", "").toLowerCase(Locale.ROOT);
    }
}
