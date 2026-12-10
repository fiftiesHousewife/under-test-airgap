package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.data.catalog.PrimaryKey;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.dialects.written.Row;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The rows a request inserted, updated and deleted in one table of a stand-in database: the table is copied beside the
 * kept versions in AIRGAP_DATA before the request, and compared with the copy after it. A row in the table and not in
 * the copy, and one in the copy and not in the table, with the same primary key, is an update, of the columns that
 * differ. Each change holds every column of a row inserted or deleted, and the columns an update changed. An
 * update changing only the columns the database, the clock or a random generator makes (see MadeColumns) is left
 * out. With H2's own commands, beneath the dialect.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Database throws what H2 throws, as it is")
public final class RowChanges {

    private final Database database;
    private final TableCsv table;

    /**
     * @param database the database, opened beneath the dialect
     * @param table the table's name, lowercased; in the first schema that has it
     * @throws Exception what H2 throws
     */
    public RowChanges(final Database database, final String table) throws Exception {
        this.database = database;
        this.table = new TableCsv(database, table);
    }

    /**
     * Copies the table's rows as they are, before the request.
     *
     * @throws Exception what H2 throws
     */
    public void keep() throws Exception {
        if (!table.isMissing()) {
            database.run(Sql.of("CREATE SCHEMA IF NOT EXISTS {}", TableCsv.KEPT_IN));
            database.run(Sql.of("DROP TABLE IF EXISTS {}", before()));
            database.run(Sql.of("CREATE TABLE {} AS SELECT * FROM {}", before(), table.qualified()));
        }
    }

    /**
     * @return each row the request inserted, updated or deleted since {@link #keep}, which drops the copy; none if the
     *     table is missing or wasn't kept
     * @throws Exception what H2 throws
     */
    public List<Row> changedSinceKept() throws Exception {
        if (table.isMissing() || !wasKept()) {
            return new ArrayList<>();
        }
        try {
            final Set<String> made = new HashSet<>(Arrays.asList(MadeColumns.of(database, table.name().toLowerCase(
                    Locale.ROOT), before()).split(",")));
            final List<Row> changes = paired(rows(table.qualified(), before()), rows(before(), table.qualified()),
                    keyOf());
            changes.removeIf(change -> change.isUpdate() && made.containsAll(change.columns().keySet()));
            return changes;
        } finally {
            database.run(Sql.of("DROP TABLE IF EXISTS {}", before()));
        }
    }

    private boolean wasKept() throws Exception {
        return !"0".equals(database.rows(Sql.of("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES"
                + " WHERE UPPER(TABLE_SCHEMA) = 'AIRGAP_DATA' AND TABLE_NAME = ?"), 1, table.name() + " before")
                .get(0)[0]);
    }

    private Sql before() {
        return Sql.of("{}.{}", TableCsv.KEPT_IN, Sql.name(table.name() + " before"));
    }

    // The primary key's columns, which a row an update changed keeps
    private List<String> keyOf() throws Exception {
        return PrimaryKey.of(database, table.schema(), table.name()).columnNames();
    }

    // The rows of one side not in the other, each column as text, as the kept versions are written
    private List<Map<String, String>> rows(final Sql side, final Sql other) throws Exception {
        final List<String> names = table.columnNames();
        final List<Map<String, String>> rows = new ArrayList<>();
        for (final String[] row : database.rows(Sql.of("SELECT {} FROM {} EXCEPT SELECT {} FROM {}",
                table.each(false), side, table.each(false), other), names.size())) {
            final Map<String, String> columns = new LinkedHashMap<>();
            for (int at = 0; at < row.length; at++) {
                columns.put(names.get(at).toLowerCase(Locale.ROOT), row[at]);
            }
            rows.add(columns);
        }
        return rows;
    }

    // Each added row an update when a removed row has its primary key, which it then isn't deleted as
    private static List<Row> paired(final List<Map<String, String>> added, final List<Map<String, String>> removed,
            final List<String> key) {
        final List<Row> changes = new ArrayList<>();
        for (final Map<String, String> row : added) {
            final Optional<Map<String, String>> was = key.isEmpty() ? Optional.empty() : removed.stream()
                    .filter(old -> key.stream().allMatch(column -> Objects.equals(old.get(column), row.get(column))))
                    .findFirst();
            was.ifPresent(removed::remove);
            changes.add(was.map(old -> differing(row, old)).orElseGet(() -> holding(Row.inserted(), row)));
        }
        removed.forEach(row -> changes.add(holding(Row.deleted(), row)));
        return changes;
    }

    private static Row holding(final Row change, final Map<String, String> columns) {
        columns.forEach(change::with);
        return change;
    }

    // The columns an update changed, with their new values
    private static Row differing(final Map<String, String> row, final Map<String, String> was) {
        final Row change = Row.updated();
        row.forEach((column, value) -> {
            if (!Objects.equals(value, was.get(column))) {
                change.with(column, value);
            }
        });
        return change;
    }
}
