package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

// The columns of a table whose values the database, the clock or a random generator makes, which a test's own run
// can't repeat: its primary and foreign keys, whose numbers a sequence or an identity gives; its dates and times; and
// its random ids, a column of the UUID type, or of text every value of which in the rows met is a UUID. A state
// checked after a request leaves them out when its columns name the marker. With H2's own commands, beneath the
// dialect; the type is compared in capitals, since H2 lowercases it in a database that lowercases names
final class MadeColumns {

    static final String MARKER = "~made";
    private static final String OWN = " AND UPPER(c.TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA', 'AIRGAP_BASELINE',"
            + " 'AIRGAP_DATA')";
    private static final String KEYS = "SELECT LOWER(k.COLUMN_NAME) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS c ON c.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA"
            + " AND c.CONSTRAINT_NAME = k.CONSTRAINT_NAME WHERE c.CONSTRAINT_TYPE IN ('PRIMARY KEY', 'FOREIGN KEY')"
            + " AND LOWER(k.TABLE_NAME) = ?" + OWN;
    private static final String TIMES = "SELECT LOWER(c.COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS c"
            + " WHERE LOWER(c.TABLE_NAME) = ?"
            + " AND (UPPER(c.DATA_TYPE) LIKE '%DATE%' OR UPPER(c.DATA_TYPE) LIKE '%TIME%'"
            + " OR UPPER(c.DATA_TYPE) = 'UUID')" + OWN;
    private static final String TEXTS = "SELECT c.COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS c"
            + " WHERE LOWER(c.TABLE_NAME) = ? AND UPPER(c.DATA_TYPE) LIKE '%CHAR%'" + OWN;
    private static final String UUID = "'^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
            + "-[0-9a-fA-F]{12}$'";

    private MadeColumns() {
    }

    // The table's made columns, lowercased, joined by commas; met: the copy holding the rows the explorer met
    static String of(final Database database, final String table, final String met) throws Exception {
        final Set<String> made = new LinkedHashSet<>();
        for (final String query : new String[] {KEYS, TIMES}) {
            new CatalogRows(database, table).of(query, 1).forEach(row -> made.add(row[0]));
        }
        for (final String[] text : new CatalogRows(database, table).of(TEXTS, 1)) {
            if (holdsOnlyUuids(database, met, "\"" + text[0].replace("\"", "\"\"") + "\"")) {
                made.add(text[0].toLowerCase(Locale.ROOT));
            }
        }
        return String.join(",", made);
    }

    // Whether the column holds a value in some row met, and every value it holds there is a UUID
    private static boolean holdsOnlyUuids(final Database database, final String met, final String column)
            throws Exception {
        final String[] counts = database.rows("SELECT COUNT(" + column + "), COUNT(CASE WHEN REGEXP_LIKE(" + column
                + ", " + UUID + ") THEN 1 END) FROM " + met, 2).get(0);
        return Long.parseLong(counts[0]) > 0 && counts[0].equals(counts[1]);
    }
}
