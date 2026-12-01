package io.github.fiftieshousewife.airgap.dialects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Statements that can change nothing in the stand-in database as it is, and so are skipped whatever they say, in any
// dialect: an UPDATE or DELETE of a table with no rows, and an INSERT from a query that reads only tables with no
// rows, as a migration's backfill is in a new database. The names a query's WITH defines aren't tables; a name that
// can't be read as a table means the statement runs.
@SuppressFBWarnings(value = "REDOS",
        justification = "Each pattern reads one statement the application itself sent, on the developer's own machine")
final class NoOps {

    private static final Pattern CHANGES_ROWS = Pattern.compile(
            "(?is)^\\s*(?:UPDATE|DELETE\\s+FROM)\\s+(?:ONLY\\s+)?([\\w.\"]+)\\b.*");
    private static final Pattern INSERTS_FROM_QUERY = Pattern.compile(
            "(?is)^\\s*INSERT\\s+INTO\\s+[\\w.\"]+\\s*(?:\\([^)]*\\))?\\s*(?:WITH|SELECT)\\b.*");
    private static final Pattern READS = Pattern.compile("(?i)\\b(?:FROM|JOIN)\\s+([\\w.\"]+)");
    private static final Pattern DEFINES = Pattern.compile(
            "(?i)(?:\\bWITH(?:\\s+RECURSIVE)?|,)\\s*(\\w+)\\s+AS\\s*\\(");

    private NoOps() {
    }

    static boolean isNoOp(final String sql, final Lookups database) {
        final Matcher changes = CHANGES_ROWS.matcher(sql);
        if (changes.matches()) {
            return database.isEmpty(changes.group(1));
        }
        return INSERTS_FROM_QUERY.matcher(sql).matches() && readsOnlyEmptyTables(sql, database);
    }

    private static boolean readsOnlyEmptyTables(final String sql, final Lookups database) {
        final Set<String> defined = new HashSet<>();
        final Matcher definition = DEFINES.matcher(sql);
        while (definition.find()) {
            defined.add(definition.group(1).toLowerCase(Locale.ROOT));
        }
        final Matcher read = READS.matcher(sql);
        boolean any = false;
        while (read.find()) {
            final String table = read.group(1);
            if (!defined.contains(table.replace("\"", "").toLowerCase(Locale.ROOT))) {
                if (!database.isEmpty(table)) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }
}
