package io.github.fiftieshousewife.airgap.dialects.data.catalog;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A table's primary key, for matching the rows of its copy of kept versions, k, to the table's, t: with an index on
 * the key in the copy, H2 finds a row's versions by its key, so keeping a table's new versions takes time in step with
 * the table, not with the table times the versions kept. With H2's own catalog, beneath the dialect
 */
public final class PrimaryKey {

    private static final String KEY = "SELECT k.COLUMN_NAME FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS c ON c.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA"
            + " AND c.CONSTRAINT_NAME = k.CONSTRAINT_NAME WHERE c.CONSTRAINT_TYPE = 'PRIMARY KEY'"
            + " AND k.TABLE_NAME = ? AND k.TABLE_SCHEMA = ? ORDER BY k.ORDINAL_POSITION";

    private final List<String> named;
    private final List<Sql> columns;

    private PrimaryKey(final List<String> named) {
        this.named = named;
        this.columns = named.stream().map(Sql::name).collect(Collectors.toList());
    }

    /**
     * @param database the database, opened beneath the dialect
     * @param schema the table's schema, as H2 holds it
     * @param table the table's name, as H2 holds it
     * @return its primary key; none if it has none
     * @throws Exception what H2 throws
     */
    public static PrimaryKey of(final Database database, final String schema, final String table) throws Exception {
        return new PrimaryKey(KnownCatalog.rows(database, "primary key of " + schema + "." + table,
                () -> database.rows(Sql.of(KEY), 1, table, schema)).stream().map(row -> row[0])
                .collect(Collectors.toList()));
    }

    /** @return whether the table has no primary key */
    public boolean isMissing() {
        return columns.isEmpty();
    }

    /** @return the key's columns, lowercased, as a row's columns are named when read */
    public List<String> columnNames() {
        return named.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toList());
    }

    /** @return the key's columns, quoted, for an index on them */
    public Sql names() {
        return Sql.joined(", ", columns);
    }

    /**
     * @param condition a condition on a row of the copy, k, and one of the table, t
     * @return each key column of k equal to t's, and then the condition, so it is only tried on the row with the key
     */
    public Sql matched(final Sql condition) {
        final List<Sql> each = columns.stream().map(column -> Sql.of("k.{} = t.{}", column, column))
                .collect(Collectors.toList());
        each.add(condition);
        return Sql.joined(" AND ", each);
    }
}
