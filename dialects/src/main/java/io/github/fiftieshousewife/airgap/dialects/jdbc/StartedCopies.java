package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.data.Baseline;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Each H2 database standing in, as the application left it once started: kept, and reverted if a statement since may
 * have changed it, table by table (see {@code Baseline}), or whole from a copy after a change to the schema. Beneath
 * the dialect, with H2's own commands, which no DSL builds, so the same in every dialect.
 */
public final class StartedCopies {

    private static final Sql CLEAR = Sql.of("DROP ALL OBJECTS");
    private static final Object LOCK = new Object();
    private static final Map<String, Opened> HOW_OPENED = new LinkedHashMap<>();
    private static final Map<String, File> KEPT = new LinkedHashMap<>();
    private static final Map<String, Baseline> BASELINES = new LinkedHashMap<>();
    private static final Map<String, Integer> CHANGES_REPLAYED = new ConcurrentHashMap<>();
    private static final Pattern READS = Pattern.compile(
            "^\\s*(?:select|with|values|show|explain|describe|set|commit|rollback|savepoint|release)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ADVANCES = Pattern.compile("nextval|next value for", Pattern.CASE_INSENSITIVE);
    private static final Pattern RESHAPES = Pattern.compile("^\\s*(?:create|alter|drop|rename)\\b",
            Pattern.CASE_INSENSITIVE);
    private static volatile boolean changed;
    private static volatile boolean reshaped;

    private StartedCopies() {
    }

    // Marks the databases changed by a statement run that isn't a plain read: a write, DDL, a procedure's call, or a
    // read that hands out a sequence's next value; and reshaped by one that makes, alters or drops something
    static void ran(final String sql) {
        changed = changed || !READS.matcher(sql).find() || ADVANCES.matcher(sql).find();
        reshaped = reshaped || RESHAPES.matcher(sql).find();
    }

    static boolean isChanged() {
        return changed;
    }

    // Remembers how a stand-in database was first opened, to open it again beneath the dialect
    static void opened(final String url, final ClassLoader loader, final Properties info) {
        synchronized (LOCK) {
            HOW_OPENED.putIfAbsent(url, new Opened(loader, info));
        }
    }

    /**
     * Keeps the reference data of each database standing in: a copy of it whole, in a file deleted when the JVM ends,
     * and each table's rows beside it.
     *
     * @throws Exception what H2 throws
     */
    public static void keepEach() throws Exception {
        synchronized (LOCK) {
            for (final Map.Entry<String, Opened> each : HOW_OPENED.entrySet()) {
                final File copy = File.createTempFile("airgap-started-", ".sql");
                copy.deleteOnExit();
                each.getValue().run(each.getKey(), Sql.of("SCRIPT TO {}", Sql.text(copy.getAbsolutePath())));
                KEPT.put(each.getKey(), copy);
                BASELINES.put(each.getKey(), each.getValue().on(each.getKey(), Baseline::keep));
            }
            changed = false;
            reshaped = false;
        }
    }

    /**
     * Reverts each database kept to its reference data, if a statement since may have changed it: each table that
     * changed, or, after a change to the schema, the whole copy.
     *
     * @throws Exception what H2 throws
     */
    public static void restoreEach() throws Exception {
        synchronized (LOCK) {
            if (!changed) {
                return;
            }
            for (final Map.Entry<String, File> each : KEPT.entrySet()) {
                final Opened opened = HOW_OPENED.get(each.getKey());
                if (reshaped || !reverted(opened, each.getKey())) {
                    opened.run(each.getKey(), CLEAR,
                            Sql.of("RUNSCRIPT FROM {}", Sql.text(each.getValue().getAbsolutePath())));
                    BASELINES.put(each.getKey(), opened.on(each.getKey(), Baseline::keep));
                    CHANGES_REPLAYED.remove(Opened.nameOf(each.getKey()));
                }
            }
            changed = false;
            reshaped = false;
        }
    }

    // Does the work on each database standing in, given its name, as its H2 URL names it: jdbc:h2:mem:<name>;...
    // How many of a database's changes to its schema a test has replayed since its whole copy was last put back
    static int replayed(final String name) {
        return CHANGES_REPLAYED.getOrDefault(name, 0);
    }

    static void replayedUpTo(final String name, final int number) {
        CHANGES_REPLAYED.put(name, number);
    }

    // The name of each database opened
    static List<String> names() {
        synchronized (LOCK) {
            return HOW_OPENED.keySet().stream().map(Opened::nameOf).collect(Collectors.toList());
        }
    }

    static void onEach(final Function<String, Opened.Work<?>> work) throws Exception {
        final Map<String, Opened> each;
        synchronized (LOCK) {
            each = new LinkedHashMap<>(HOW_OPENED);
        }
        for (final Map.Entry<String, Opened> one : each.entrySet()) {
            one.getValue().on(one.getKey(), work.apply(Opened.nameOf(one.getKey())));
        }
    }

    // False where a table's rows can't be put back as they were kept, such as after a column was added
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    private static boolean reverted(final Opened opened, final String url) {
        try {
            return opened.on(url, BASELINES.get(url)::revert);
        } catch (Exception unrevertable) {
            return false;
        }
    }
}
