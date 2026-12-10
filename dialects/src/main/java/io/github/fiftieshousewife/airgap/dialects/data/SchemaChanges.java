package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Each change to a stand-in database's schema made while the explorer runs, as a table an application makes for data
 * a person defines: kept as the H2 statements that make it, {@code <database>/~schema/<n>.sql} in the data folder,
 * and logged as the state {@code <database>/~schema@<n>} (TABLE names the schema in place of a table), the number
 * of changes so far, so a generated test replays
 * the changes its request met before it loads the rows. A change is found by comparing H2's script of the schema
 * before the statement and after it, at the database's next statement: a table that went, or changed, is dropped and
 * made again, with whatever names it; an index or constraint dropped alone is not replayed (see SchemaReplay).
 */
public final class SchemaChanges {

    public static final String TABLE = "~schema";
    static final String SEPARATOR = "\n;\n";
    private static final Pattern SCHEMA_STATEMENT = Pattern.compile("^\\s*(create|alter|drop|rename)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MADE_TABLE = Pattern.compile("^CREATE [A-Z ]*TABLE (\"[^\"]+\"\\.\"[^\"]+\")");
    private static final Pattern RESTART = Pattern.compile(" RESTART WITH \\d+");
    private static final Map<String, List<String>> BEFORE = new ConcurrentHashMap<>();

    private SchemaChanges() {
    }

    /**
     * @param sql a statement run on a stand-in database
     * @return whether it may change a schema
     */
    public static boolean changes(final String sql) {
        return SCHEMA_STATEMENT.matcher(sql).find();
    }

    /**
     * Before each statement while the data is kept: the change an earlier one made, kept; and for one that may change
     * the schema, the script before it, and the state it met.
     *
     * @param sql the statement
     * @param database its database's folder in the data folder, named as the database is
     * @param script reads the database's schema as H2 scripts it; null if it can't be read
     * @return the states to log, {@code <database>/~schema@<n>}
     * @throws Exception what H2 throws, or if the change can't be written
     */
    public static List<String> ran(final String sql, final File database, final Callable<List<String>> script)
            throws Exception {
        final List<String> states = new ArrayList<>();
        final List<String> before = BEFORE.remove(database.getPath());
        List<String> now = null;
        if (before != null) {
            now = script.call();
            states.addAll(written(database, made(before, now)));
        }
        if (changes(sql)) {
            BEFORE.put(database.getPath(), now == null ? script.call() : now);
            states.add(database.getName() + "/" + TABLE + "@" + countIn(database));
        }
        return states;
    }

    /** Forgets the scripts kept for a statement that hasn't been followed by another, for a run starting afresh. */
    public static void forgotten() {
        BEFORE.clear();
    }

    /**
     * @param database the database, opened beneath the dialect
     * @return each statement of H2's script of its schema, but for comments and where each identity restarts
     * @throws Exception what H2 throws
     */
    public static List<String> scriptOf(final Database database) throws Exception {
        return database.rows(Sql.of("SCRIPT NODATA"), 1).stream().map(row -> row[0])
                .filter(line -> !line.startsWith("--"))
                .map(line -> RESTART.matcher(line).replaceAll("")).collect(Collectors.toList());
    }

    // What makes the schema after from the one before: each table gone or changed dropped, then each statement new,
    // or naming a table dropped, in the script's order
    static List<String> made(final List<String> before, final List<String> after) {
        final List<String> made = new ArrayList<>();
        final List<String> dropped = new ArrayList<>();
        before.stream().filter(statement -> !after.contains(statement)).map(SchemaChanges::tableMadeBy)
                .filter(table -> !table.isEmpty()).forEach(table -> {
                    dropped.add(table);
                    made.add(Sql.of("DROP TABLE IF EXISTS {} CASCADE", Sql.scripted(table)).toString());
                });
        after.stream().filter(statement -> !before.contains(statement)
                || dropped.stream().anyMatch(statement::contains)).forEach(made::add);
        return made;
    }

    private static String tableMadeBy(final String statement) {
        final Matcher made = MADE_TABLE.matcher(statement);
        return made.find() ? made.group(1) : "";
    }

    private static List<String> written(final File database, final List<String> made) throws IOException {
        if (made.isEmpty()) {
            return Collections.emptyList();
        }
        final File changes = new File(database, TABLE);
        Files.createDirectories(changes.toPath());
        final int number = countIn(database) + 1;
        Files.write(new File(changes, number + ".sql").toPath(),
                String.join(SEPARATOR, made).getBytes(StandardCharsets.UTF_8));
        return Arrays.asList(database.getName() + "/" + TABLE + "@" + number);
    }

    private static int countIn(final File database) {
        final String[] files = new File(database, TABLE).list();
        return files == null ? 0 : files.length;
    }
}
