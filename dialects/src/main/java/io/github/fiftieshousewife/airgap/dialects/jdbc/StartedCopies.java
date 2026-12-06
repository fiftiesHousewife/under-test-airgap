package io.github.fiftieshousewife.airgap.dialects.jdbc;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * A copy of each H2 database standing in, as the application left it once started: kept when asked, and restored
 * before each class of tests, so each starts from the same rows. Taken from H2 beneath the dialect, with H2's own
 * commands, which no DSL builds, so it works the same in every dialect and for every way the schema was made.
 */
public final class StartedCopies {

    private static final String KEEP = "SCRIPT TO '%s'";
    private static final String CLEAR = "DROP ALL OBJECTS";
    private static final String RESTORE = "RUNSCRIPT FROM '%s'";
    private static final Object LOCK = new Object();
    private static final Map<String, Opened> HOW_OPENED = new LinkedHashMap<>();
    private static final Map<String, File> KEPT = new LinkedHashMap<>();

    private StartedCopies() {
    }

    // Opens an H2 database beneath the dialect, through the H2 the application's class loader has
    static Object openH2(final ClassLoader loader, final String url, final Properties info) throws Exception {
        final Class<?> h2 = Class.forName("org.h2.Driver", true, loader);
        return Calls.called(h2.getMethod("connect", String.class, Properties.class), h2.getMethod("load").invoke(null),
                new Object[] {url, info});
    }

    // Remembers how a stand-in database was first opened, to open it again beneath the dialect
    static void opened(final String url, final ClassLoader loader, final Properties info) {
        synchronized (LOCK) {
            HOW_OPENED.putIfAbsent(url, new Opened(loader, info));
        }
    }

    /**
     * Keeps a copy of each database standing in, in a temporary file deleted when the JVM ends.
     *
     * @throws Exception what H2 throws
     */
    public static void keepEach() throws Exception {
        synchronized (LOCK) {
            for (final Map.Entry<String, Opened> each : HOW_OPENED.entrySet()) {
                final File copy = File.createTempFile("airgap-started-", ".sql");
                copy.deleteOnExit();
                each.getValue().run(each.getKey(), String.format(Locale.ROOT, KEEP, copy.getAbsolutePath()));
                KEPT.put(each.getKey(), copy);
            }
        }
    }

    /**
     * Puts each database kept back as it was kept: everything in it dropped, then its copy run.
     *
     * @throws Exception what H2 throws
     */
    public static void restoreEach() throws Exception {
        synchronized (LOCK) {
            for (final Map.Entry<String, File> each : KEPT.entrySet()) {
                HOW_OPENED.get(each.getKey()).run(each.getKey(), CLEAR,
                        String.format(Locale.ROOT, RESTORE, each.getValue().getAbsolutePath()));
            }
        }
    }

    // The class loader that has H2, and the login the application gave
    private static final class Opened {

        private final ClassLoader loader;
        private final Properties info;

        Opened(final ClassLoader loader, final Properties info) {
            this.loader = loader;
            this.info = info;
        }

        void run(final String url, final String... commands) throws Exception {
            final Object connection = openH2(loader, url, info);
            try {
                final Object statement = Calls.call(connection, "createStatement");
                for (final String command : commands) {
                    Calls.call(statement, "execute", command);
                }
            } finally {
                Calls.call(connection, "close");
            }
        }
    }
}
