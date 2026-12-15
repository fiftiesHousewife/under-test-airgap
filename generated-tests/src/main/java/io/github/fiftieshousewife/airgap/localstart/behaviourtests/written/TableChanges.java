package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The rows of one table a request changed, from the versions it met to those after it: a version only after is a row
// inserted, one only before a row deleted, and one of each with the same primary key a row updated, holding the
// columns it changed. The primary key is left out, a column a test's run fills afresh is compared by its form, and an
// update that only sets such columns is left out with them
final class TableChanges {

    private final String table;
    private final Map<Long, Map<String, String>> versions;
    private final ColumnsLeftOut leftOut;

    TableChanges(final String table, final Map<Long, Map<String, String>> versions, final ColumnsLeftOut leftOut) {
        this.table = table;
        this.versions = versions;
        this.leftOut = leftOut;
    }

    List<Map<String, Object>> between(final Set<Long> before, final Set<Long> after) {
        final List<Map<String, String>> removed = rowsOnlyIn(before, after);
        final List<Map<String, Object>> insertedOrUpdated = rowsOnlyIn(after, before).stream()
                .map(row -> changeOf(row, removed)).filter(Optional::isPresent).map(Optional::get)
                .collect(Collectors.toList());
        return Stream.concat(insertedOrUpdated.stream(), removed.stream()
                .map(row -> RowsWritten.row(table, "deleted", compared(row)))).collect(Collectors.toList());
    }

    // An update if a row removed has its primary key, which then isn't deleted; nothing if it changed only columns
    // left out
    private Optional<Map<String, Object>> changeOf(final Map<String, String> row,
            final List<Map<String, String>> removed) {
        final Optional<Map<String, String>> was = sameKey(removed, row);
        if (!was.isPresent()) {
            return Optional.of(RowsWritten.row(table, "inserted", compared(row)));
        }
        removed.remove(was.get());
        final Map<String, Object> changed = compared(Columns.where(row, (column, value) ->
                !Objects.equals(value, was.get().get(column))));
        return changed.values().stream().allMatch(TableChanges::onlySet) ? Optional.empty()
                : Optional.of(RowsWritten.row(table, "updated", changed));
    }

    private List<Map<String, String>> rowsOnlyIn(final Set<Long> in, final Set<Long> notIn) {
        return in.stream().filter(number -> !notIn.contains(number)).map(versions::get).filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private Optional<Map<String, String>> sameKey(final List<Map<String, String>> removed,
            final Map<String, String> row) {
        final List<String> key = leftOut.primaryKey(table);
        final List<String> wanted = keyOf(row, key);
        return key.isEmpty() ? Optional.empty() : removed.stream().filter(old -> keyOf(old, key).equals(wanted))
                .findFirst();
    }

    private static List<String> keyOf(final Map<String, String> row, final List<String> key) {
        return key.stream().map(row::get).collect(Collectors.toList());
    }

    // Each column but the primary key: its value, or the form it is compared by
    private Map<String, Object> compared(final Map<String, String> columns) {
        final Map<String, Object> compared = new LinkedHashMap<>();
        columns.forEach((column, value) -> {
            if (!leftOut.leavesOut(table, column, value)) {
                compared.put(column, leftOut.formOf(table, column, value).<Object>map(form -> form).orElse(value));
            }
        });
        return compared;
    }

    private static boolean onlySet(final Object value) {
        return value instanceof ColumnForm && ((ColumnForm) value).onlySet();
    }
}
