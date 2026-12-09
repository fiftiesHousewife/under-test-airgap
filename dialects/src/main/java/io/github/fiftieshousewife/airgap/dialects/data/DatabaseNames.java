package io.github.fiftieshousewife.airgap.dialects.data;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

/**
 * The stand-in database a test's data is loaded into. The data names each database as the explorer's run opened it,
 * by the name the application's own URL gave; a component written for testing may open it under its system's id
 * instead. The class path's {@code airgap/data/databases.properties}, written with the data, maps one to the other.
 */
public final class DatabaseNames {

    public static final String FILE = "airgap/data/databases.properties";

    private DatabaseNames() {
    }

    /**
     * @param named the database the data names
     * @param started the stand-in databases open now
     * @return the one named, if it is open; else the one the names file maps it to
     * @throws IOException if the names file can't be read
     */
    public static String startedAs(final String named, final List<String> started) throws IOException {
        return started.contains(named) ? named : mapped().getProperty(named, named);
    }

    private static Properties mapped() throws IOException {
        final Properties names = new Properties();
        final ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream in = loader == null ? null : loader.getResourceAsStream(FILE)) {
            if (in != null) {
                names.load(in);
            }
        }
        return names;
    }
}
