package io.github.fiftieshousewife.airgap.dialects.data.catalog;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The rows queries of H2's catalog gave, kept for each database by its name until a statement changes a schema (see
 * ForeignKeys#ran): a table's keys and columns are read for each table saved or checked, and a catalog query costs more
 * than the work it serves.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Database throws what H2 throws, as it is")
public final class KnownCatalog {

    private static final Map<String, List<String[]>> KNOWN = new ConcurrentHashMap<>();

    private KnownCatalog() {
    }

    /**
     * @param database the database, opened beneath the dialect
     * @param asked what the query asks, the same text for the same rows in one database
     * @param query the query, run only when the rows aren't kept
     * @return its rows
     * @throws Exception what H2 throws
     */
    public static List<String[]> rows(final Database database, final String asked,
            final Callable<List<String[]>> query) throws Exception {
        final String key = database.rows(Sql.of("SELECT DATABASE()"), 1).get(0)[0] + " " + asked;
        final List<String[]> known = KNOWN.get(key);
        if (known != null) {
            return known;
        }
        final List<String[]> rows = query.call();
        KNOWN.put(key, rows);
        return rows;
    }

    /** Forgets every row kept, as after a statement that changes a schema. */
    public static void forgotten() {
        KNOWN.clear();
    }
}
