package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.LinkedHashSet;
import java.util.Set;

// The columns of a table whose values the database or the clock makes, which a test's own run can't repeat: its
// primary and foreign keys, whose numbers a sequence or an identity gives, and its dates and times. A state checked
// after a request leaves them out when its columns name the marker. With H2's own commands, beneath the dialect; the
// type is compared in capitals, since H2 lowercases it in a database that lowercases names
final class MadeColumns {

    static final String MARKER = "~made";
    private static final String KEYS = "SELECT LOWER(k.COLUMN_NAME) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS c ON c.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA"
            + " AND c.CONSTRAINT_NAME = k.CONSTRAINT_NAME WHERE c.CONSTRAINT_TYPE IN ('PRIMARY KEY', 'FOREIGN KEY')"
            + " AND LOWER(k.TABLE_NAME) = ?"
            + " AND UPPER(k.TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA', 'AIRGAP_BASELINE', 'AIRGAP_DATA')";
    private static final String TIMES = "SELECT LOWER(c.COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS c"
            + " WHERE LOWER(c.TABLE_NAME) = ?"
            + " AND (UPPER(c.DATA_TYPE) LIKE '%DATE%' OR UPPER(c.DATA_TYPE) LIKE '%TIME%')"
            + " AND UPPER(c.TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA', 'AIRGAP_BASELINE', 'AIRGAP_DATA')";

    private MadeColumns() {
    }

    // The table's made columns, lowercased, joined by commas
    static String of(final Database database, final String table) throws Exception {
        final Set<String> made = new LinkedHashSet<>();
        for (final String query : new String[] {KEYS, TIMES}) {
            database.rows(query, 1, table).forEach(row -> made.add(row[0]));
        }
        return String.join(",", made);
    }
}
