package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.data.catalog.CatalogRows;
import io.github.fiftieshousewife.airgap.dialects.data.catalog.KnownCatalog;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// The columns of a table whose values the database, the clock or a random generator makes, which a test's own run
// can't repeat: its primary and foreign keys, whose numbers a sequence or an identity gives; its dates and times; and
// its random ids, a column of the UUID type, or of text every value of which in the rows met is a UUID; and its salted
// password hashes, a text column some value of which is in a salted hash's own format, as bcrypt writes it. A state
// checked after a request leaves them out when its columns name the marker. With H2's own commands, beneath the
// dialect; the type is compared in capitals, since H2 lowercases it in a database that lowercases names
final class MadeColumns {

    static final String MARKER = "~made";

    private static final Sql UUID = Sql.text("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
            + "-[0-9a-fA-F]{12}$");
    private static final Sql SALTED = Sql.text("^(\\{[A-Za-z0-9-]+\\})?\\$(2[abxy]?|argon2(id|i|d)|[56]"
            + "|pbkdf2[A-Za-z0-9-]*|scrypt)\\$");

    private MadeColumns() {
    }

    // The table's made columns, lowercased, joined by commas; met: the copy holding the rows the explorer met
    static String of(final Database database, final String table, final Sql met) throws Exception {
        final Set<String> made = new LinkedHashSet<>();
        for (final String query : new String[] {SqlFile.text("made-columns-keys"),
                SqlFile.text("made-columns-times")}) {
            catalog(database, table, query).forEach(row -> made.add(row[0]));
        }
        for (final String[] text : catalog(database, table, SqlFile.text("made-columns-texts"))) {
            if (holdsRandomValues(database, met, Sql.name(text[0]))) {
                made.add(text[0].toLowerCase(Locale.ROOT));
            }
        }
        return String.join(",", made);
    }

    private static List<String[]> catalog(final Database database, final String table, final String query)
            throws Exception {
        return KnownCatalog.rows(database, table + " " + query, () -> new CatalogRows(database, table).of(query, 1));
    }

    // Whether the column holds a value in some row met and every value it holds there is a UUID, or some value is a
    // salted hash
    private static boolean holdsRandomValues(final Database database, final Sql met, final Sql column)
            throws Exception {
        final String[] counts = database.rows(Sql.of("SELECT COUNT({}), COUNT(CASE WHEN REGEXP_LIKE({}, {}) THEN 1"
                + " END), COUNT(CASE WHEN REGEXP_LIKE({}, {}) THEN 1 END) FROM {}", column, column, UUID, column,
                SALTED, met), 3).get(0);
        return Long.parseLong(counts[0]) > 0 && counts[0].equals(counts[1]) || Long.parseLong(counts[2]) > 0;
    }
}
