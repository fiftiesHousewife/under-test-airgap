package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.ReadValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values rows hold, by column, named table.column with no schema: each value the application read from a row, had
// generated as a key or bound into a column an insert wrote, the last few a column held, newest first. A key read with
// an identity function, such as lastval(), after an insert on the same thread is the key of that insert's table, and
// held by each of its columns its inserts don't list, as an identity column is left out. A parameter looked up by a
// column is sent these, so it names a row that exists, the row made last first. A value in a column with no table
// named, and an empty value, are not kept.
final class RowValues {

    private static final int KEPT = 16;
    private static final Pattern IDENTITY_READ = Pattern.compile("(?is)\\s*select\\s+(?:(?:lastval|currval|identity"
            + "|scope_identity|last_insert_id)\\s*\\(.*|@@identity.*)");
    private final Map<String, Set<String>> byColumn = new HashMap<>();
    private final Map<String, Set<String>> keysByTable = new HashMap<>();
    private final Map<String, Set<String>> listedByTable = new HashMap<>();
    private final Map<String, String> insertedBy = new HashMap<>();
    private final Set<String> held = new HashSet<>();

    void noted(final Got got, final String written) {
        final boolean keyRead = isKeyRead(got, written);
        got.getValues().stream().filter(each -> each.getText() != null).forEach(each -> {
            if (keyRead) {
                keep(keysByTable, insertedBy.get(got.getThread()), each.getText());
                held.add(insertedBy.get(got.getThread()));
            } else {
                keepIn(ValueOrigins.columnOf(got, each, written), each.getText());
            }
        });
    }

    boolean isKeyRead(final Got got, final String written) {
        return written.isEmpty() && insertedBy.containsKey(got.getThread())
                && IDENTITY_READ.matcher(got.getSql()).matches();
    }

    // The keys the result holds, if it is generated keys or a key read after an insert
    List<String> keysIn(final Got got, final String written) {
        return got.isGeneratedKeys() || isKeyRead(got, written) ? got.getValues().stream().map(ReadValue::getText)
                .filter(Objects::nonNull).collect(Collectors.toList()) : Collections.emptyList();
    }

    // A value an insert on the thread bound into the column
    void inserted(final String thread, final Column column, final String value) {
        if ("value".equals(column.getHow()) && "insert".equals(column.getKind())) {
            keepIn(column.getName(), value);
            final String plain = plain(column.getName());
            if (plain.indexOf('.') > 0) {
                listedByTable.computeIfAbsent(tableOf(plain), ignoredTable -> new HashSet<>()).add(plain);
                insertedBy.put(thread, tableOf(plain));
            }
        }
    }

    private void keepIn(final String column, final String value) {
        if (column.indexOf('.') > 0 && !value.isEmpty()) {
            keep(byColumn, column, value);
            held.add(tableOf(plain(column)));
        }
    }

    private static void keep(final Map<String, Set<String>> into, final String name, final String value) {
        if (value.isEmpty()) {
            return;
        }
        final Set<String> values = into.computeIfAbsent(plain(name), ignoredEach -> new LinkedHashSet<>());
        values.remove(value);
        values.add(value);
        if (values.size() > KEPT) {
            values.remove(values.iterator().next());
        }
    }

    List<String> of(final String column) {
        final String plain = plain(column);
        final List<String> values = new ArrayList<>(byColumn.getOrDefault(plain, Collections.emptySet()));
        if (plain.indexOf('.') > 0 && !listedByTable.getOrDefault(tableOf(plain), Collections.emptySet())
                .contains(plain)) {
            values.addAll(keysByTable.getOrDefault(tableOf(plain), Collections.emptySet()));
        }
        Collections.reverse(values);
        return values.stream().distinct().collect(Collectors.toList());
    }

    // Whether a row of the table has been seen: read, written, or its key generated
    boolean holdsRows(final String table) {
        return held.contains(table);
    }

    private static String tableOf(final String plain) {
        return plain.substring(0, plain.lastIndexOf('.'));
    }

    // The column as table.column, any schema before the table left off
    private static String plain(final String column) {
        final int dot = column.lastIndexOf('.', column.lastIndexOf('.') - 1);
        return column.substring(dot + 1);
    }
}
