package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The tables migration tools keep their own history and locks in: Liquibase's, Flyway's, and Flyway's before version
 * 3. A tool asks for its table before making it, on a new database, and carries on when the table isn't there, so a
 * statement on one rejected for a missing table fails on the real database too: it says nothing about H2.
 */
public final class MigrationTools {

    private static final Pattern TABLES = Pattern.compile(
            "\\b(databasechangeloglock|databasechangelog|flyway_schema_history|schema_version)\\b");
    private static final Set<Integer> TABLE_NOT_FOUND = new HashSet<>(Arrays.asList(42_102, 42_103, 42_104));

    private MigrationTools() {
    }

    /**
     * @param sql the statement sent
     * @param code H2's error code for it
     * @return whether it is a migration tool asking for its own table before it has made it
     */
    public static boolean isLookingForItsOwnTable(final String sql, final int code) {
        return TABLE_NOT_FOUND.contains(code) && TABLES.matcher(sql.toLowerCase(Locale.ROOT)).find();
    }
}
