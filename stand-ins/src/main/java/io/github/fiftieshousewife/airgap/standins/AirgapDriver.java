package io.github.fiftieshousewife.airgap.standins;

import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import io.github.fiftieshousewife.airgap.dialects.jdbc.StartedCopies;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * A JDBC driver for {@code jdbc:airgap:<dialect>:<database>} URLs, such as {@code jdbc:airgap:postgresql:orders}. Each
 * connection is to H2 in memory, in the dialect's mode, with the dialect's rules applied to every statement, as the
 * airgap agent applies them under local start. The URL may name the database's schema, its procedures' stubs and the
 * project's own rules: {@code ;schema=testing/airgap-schemas/orders.sql;stubs=<file>;rules=<folder>}, each a path
 * from the folder the component runs in. The schema runs once, on the first connection to each database.
 *
 * <p>Registered through {@code META-INF/services/java.sql.Driver}, so a URL in the component's settings, such as
 * {@code spring.datasource.url}, is all it takes.</p>
 */
@SuppressForbidden("java.sql.Driver declares getParentLogger, which names java.util.logging's Logger; the driver logs"
        + " nothing, so it names the type and never uses it")
public final class AirgapDriver implements Driver {

    static {
        try {
            DriverManager.registerDriver(new AirgapDriver());
        } catch (SQLException failed) {
            throw new IllegalStateException("airgap: the stand-in driver couldn't register", failed);
        }
    }

    /**
     * Keeps a copy of each database the driver stands in for, as it is now: called once the application has started.
     *
     * @throws Exception what H2 throws
     */
    public static void keepEach() throws Exception {
        StartedCopies.keepEach();
    }

    /**
     * Puts each database kept back as it was kept, before each class of tests.
     *
     * @throws Exception what H2 throws
     */
    public static void restoreEach() throws Exception {
        StartedCopies.restoreEach();
    }

    @Override
    public boolean acceptsURL(final String url) {
        return url != null && url.startsWith(StandInUrl.PREFIX);
    }

    @Override
    public Connection connect(final String url, final Properties info) throws SQLException {
        return acceptsURL(url) ? opened(url, info) : null;
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    private static Connection opened(final String url, final Properties info) throws SQLException {
        try {
            return open(StandInUrl.of(url), info);
        } catch (SQLException rejected) {
            throw rejected;
        } catch (Exception failed) {
            throw new SQLException("airgap: couldn't open the stand-in for " + url + ": " + failed.getMessage(),
                    failed);
        }
    }

    private static Connection open(final StandInUrl standIn, final Properties info) throws Exception {
        return (Connection) new H2StandIns(AirgapDriver.class.getClassLoader(), standIn.rules())
                .connect(standIn.getDatabase(), info == null ? new Properties() : info);
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(final String url, final Properties info) {
        return new DriverPropertyInfo[0];
    }

    @Override
    public int getMajorVersion() {
        return 1;
    }

    @Override
    public int getMinorVersion() {
        return 0;
    }

    @Override
    public boolean jdbcCompliant() {
        return false;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException("airgap: the stand-in driver doesn't log");
    }
}
