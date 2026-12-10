package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.Properties;

// How a stand-in database was first opened: the class loader that has H2, and the login the application gave; so it
// can be opened again beneath the dialect, for the work on its data (see StartedCopies, TableData)
final class Opened {

    private final ClassLoader loader;
    private final Properties info;

    Opened(final ClassLoader loader, final Properties info) {
        this.loader = loader;
        this.info = info;
    }

    // Opens an H2 database beneath the dialect, through the H2 the application's class loader has
    static Object openH2(final ClassLoader loader, final String url, final Properties info) throws Exception {
        final Class<?> h2 = Class.forName("org.h2.Driver", true, loader);
        return Calls.called(h2.getMethod("connect", String.class, Properties.class), h2.getMethod("load").invoke(null),
                new Object[] {url, info});
    }

    // The database's name, as its H2 URL names it: jdbc:h2:mem:<name>;<settings>
    static String nameOf(final String url) {
        final int settings = url.indexOf(';');
        final String bare = settings < 0 ? url : url.substring(0, settings);
        return bare.substring(bare.lastIndexOf(':') + 1);
    }

    <T> T on(final String url, final Work<T> work) throws Exception {
        final Object connection = openH2(loader, url, info);
        try {
            return work.on(new Lookups(connection));
        } finally {
            Calls.call(connection, "close");
        }
    }

    void run(final String url, final Sql... commands) throws Exception {
        on(url, database -> {
            for (final Sql command : commands) {
                database.run(command);
            }
            return null;
        });
    }

    // Work on a database opened beneath the dialect
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "What H2 throws, by reflection, is thrown as it is, whatever it is")
    interface Work<T> {
        T on(Lookups database) throws Exception;
    }
}
