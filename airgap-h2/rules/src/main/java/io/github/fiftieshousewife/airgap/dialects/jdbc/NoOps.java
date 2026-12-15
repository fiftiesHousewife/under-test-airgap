package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Statements that can change nothing in the stand-in database as it is, in any dialect, as a migration's backfill
// can't in a new database: an UPDATE or DELETE of a table with no rows, skipped whatever it says; and an INSERT from a
// query whose result is surely empty, skipped only once H2 has rejected it. A query's result is surely empty when every
// table it reads has no rows, every SELECT in it reads FROM a table (a SELECT of constants, as in a seed's
// INSERT ... SELECT ... WHERE NOT EXISTS, gives a row), and it has no aggregate without a GROUP BY (COUNT(*) of no rows
// is a row). The names a query's WITH defines aren't tables; a name that can't be read as a table means it runs.
@SuppressFBWarnings(value = "REDOS",
        justification = "Each pattern reads one statement the application itself sent, on the developer's own machine")
final class NoOps {

    private static final Pattern CHANGES_ROWS = Pattern.compile(
            "(?is)^\\s*(?:UPDATE|DELETE\\s+FROM)\\s+(?:ONLY\\s+)?([\\w.\"]+)\\b.*");
    private static final Pattern INSERTS_FROM_QUERY = Pattern.compile(
            "(?is)^\\s*INSERT\\s+INTO\\s+[\\w.\"]+\\s*(?:\\([^)]*\\))?\\s*(?:WITH|SELECT)\\b.*");
    private static final Pattern SELECT = Pattern.compile("(?i)\\bSELECT\\b");
    private static final Pattern FROM = Pattern.compile("(?i)\\bFROM\\b");
    private static final Pattern GROUP_BY = Pattern.compile("(?i)\\bGROUP\\s+BY\\b");
    private static final Pattern AGGREGATE = Pattern.compile(
            "(?i)\\b(?:COUNT|SUM|MIN|MAX|AVG|STRING_AGG|ARRAY_AGG|JSON_AGG|JSONB_AGG|BOOL_AND|BOOL_OR|EVERY)\\s*\\(");
    private static final Pattern READS = Pattern.compile("(?i)\\b(?:FROM|JOIN)\\s+([\\w.\"]+)");
    private static final Pattern DEFINES = Pattern.compile(
            "(?i)(?:\\bWITH(?:\\s+RECURSIVE)?|,)\\s*(\\w+)\\s+AS\\s*\\(");

    private NoOps() {
    }

    static boolean changesNoRows(final String sql, final Lookups database) {
        final Matcher changes = CHANGES_ROWS.matcher(sql);
        return changes.matches() && database.isEmpty(changes.group(1));
    }

    static boolean insertsNoRows(final String sql, final Lookups database) {
        return INSERTS_FROM_QUERY.matcher(sql).matches() && givesNoRowOfItsOwn(sql)
                && readsOnlyEmptyTables(sql, database);
    }

    // Every SELECT reads FROM a table, and no aggregate is without a GROUP BY
    private static boolean givesNoRowOfItsOwn(final String sql) {
        return count(SELECT, sql) <= count(FROM, sql)
                && (!AGGREGATE.matcher(sql).find() || GROUP_BY.matcher(sql).find());
    }

    private static int count(final Pattern word, final String sql) {
        final Matcher found = word.matcher(sql);
        int count = 0;
        while (found.find()) {
            count++;
        }
        return count;
    }

    private static boolean readsOnlyEmptyTables(final String sql, final Lookups database) {
        final List<String> tables = tablesRead(sql);
        return !tables.isEmpty() && tables.stream().allMatch(database::isEmpty);
    }

    // The tables the query reads, leaving out the names its WITH defines
    private static List<String> tablesRead(final String sql) {
        final Set<String> defined = new HashSet<>();
        final Matcher definition = DEFINES.matcher(sql);
        while (definition.find()) {
            defined.add(definition.group(1).toLowerCase(Locale.ROOT));
        }
        final List<String> tables = new ArrayList<>();
        final Matcher read = READS.matcher(sql);
        while (read.find()) {
            if (!defined.contains(read.group(1).replace("\"", "").toLowerCase(Locale.ROOT))) {
                tables.add(read.group(1));
            }
        }
        return tables;
    }
}
