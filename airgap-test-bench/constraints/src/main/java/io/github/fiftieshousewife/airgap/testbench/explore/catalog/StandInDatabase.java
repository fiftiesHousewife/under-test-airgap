package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.Properties;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

/**
 * A database standing in, reached through the H2 server the agent started for it: its H2 URL, as the application's
 * connections open it, and a connection made with the H2 the application loaded, from the jar the agent found it in.
 */
@Builder(access = AccessLevel.PACKAGE)
public final class StandInDatabase {

    @Getter
    private final String database;
    @Getter(AccessLevel.PACKAGE)
    private final String url;
    private final String user;
    private final File jar;

    // The database's name as the stand-in names its data, the URL's last part: mem:orders gives orders
    String name() {
        final int settings = database.indexOf(';');
        final String bare = settings < 0 ? database : database.substring(0, settings);
        return bare.substring(bare.lastIndexOf(':') + 1);
    }

    /**
     * @return a connection to the database, which the caller closes
     * @throws SQLException if H2 can't be loaded from its jar, or the server refuses the connection
     */
    @SuppressFBWarnings(value = {"DP_CREATE_CLASSLOADER_INSIDE_DO_PRIVILEGED", "HARD_CODE_PASSWORD"},
            justification = "Loads the application's own H2, from the jar the agent found it in, in the loop's JVM; "
                    + "the stand-in's own user has no password, and the server accepts only the run's key")
    public Connection connect() throws SQLException {
        final Properties login = new Properties();
        login.setProperty("user", user);
        login.setProperty("password", "");
        try {
            final ClassLoader h2 = new URLClassLoader(new URL[] {jar.toURI().toURL()},
                    Driver.class.getClassLoader());
            final Driver driver = (Driver) Class.forName("org.h2.Driver", true, h2).getDeclaredConstructor()
                    .newInstance();
            return driver.connect(url, login);
        } catch (ReflectiveOperationException | MalformedURLException | ClassCastException unloaded) {
            throw new SQLException("airgap: H2's driver couldn't be loaded from " + jar, unloaded);
        }
    }
}
