package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.data.catalog.KnownCatalog;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The tables a foreign key ties to each table of a stand-in database, either way: a write to one makes the database
 * check the other, with no statement naming it, as a delete is blocked by a row that refers to the one deleted. Read
 * from H2's catalog once for each database, and again after a statement changes its schema.
 */
public final class ForeignKeys {

    private static final String KEYS = "SELECT LOWER(c.TABLE_NAME), LOWER(p.TABLE_NAME)"
            + " FROM INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS r"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS c ON c.CONSTRAINT_SCHEMA = r.CONSTRAINT_SCHEMA"
            + " AND c.CONSTRAINT_NAME = r.CONSTRAINT_NAME"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS p ON p.CONSTRAINT_SCHEMA = r.UNIQUE_CONSTRAINT_SCHEMA"
            + " AND p.CONSTRAINT_NAME = r.UNIQUE_CONSTRAINT_NAME";
    private static final Map<String, Map<String, Set<String>>> KNOWN = new ConcurrentHashMap<>();

    private ForeignKeys() {
    }

    /**
     * The tables tied by a key to one a statement writes to, in the same database.
     *
     * @param written the table written to, as {@code <database>/<table>}
     * @param reading reads a database's keys, by its name, when they aren't known
     * @return each table tied to it, as {@code <database>/<table>}
     */
    public static Set<String> tiedTo(final String written, final Function<String, Map<String, Set<String>>> reading) {
        final int slash = written.indexOf('/');
        final String database = written.substring(0, slash);
        final Set<String> tied = new HashSet<>();
        KNOWN.computeIfAbsent(database, reading).getOrDefault(written.substring(slash + 1), Collections.emptySet())
                .forEach(table -> tied.add(database + "/" + table));
        return tied;
    }

    /**
     * Forgets every database's keys, and what KnownCatalog keeps, after a statement that may change a schema, so they
     * are read again.
     *
     * @param sql a statement run on a stand-in database
     */
    public static void ran(final String sql) {
        if (SchemaChanges.changes(sql)) {
            KNOWN.clear();
            KnownCatalog.forgotten();
        }
    }

    /**
     * @param database the database, opened beneath the dialect
     * @return for each table, lowercased, the tables a key ties it to, either way
     * @throws Exception what H2 throws
     */
    public static Map<String, Set<String>> readFrom(final Database database) throws Exception {
        final Map<String, Set<String>> tied = new HashMap<>();
        database.rows(Sql.of(KEYS), 2).forEach(key -> {
            tied.computeIfAbsent(key[0].toLowerCase(Locale.ROOT), table -> new HashSet<>()).add(key[1]);
            tied.computeIfAbsent(key[1].toLowerCase(Locale.ROOT), table -> new HashSet<>()).add(key[0]);
        });
        return tied;
    }
}
