package io.github.fiftieshousewife.airgap.agent.jdbc;

/**
 * The dialect of a JDBC connection or statement, from its class's package: {@code org.postgresql.} is Postgres,
 * {@code org.h2.} is H2, and so on for the drivers of the common databases. Null for a class from no driver, such as
 * a connection pool's wrapper, whose statements are recorded by the driver's classes beneath it.
 */
public final class SqlDialects {

    private static final String[][] DRIVERS = {
        {"org.postgresql.", "postgresql"}, {"org.h2.", "h2"}, {"oracle.jdbc.", "oracle"}, {"com.mysql.", "mysql"},
        {"org.mariadb.", "mysql"}, {"com.microsoft.sqlserver.", "sqlserver"}, {"net.sourceforge.jtds.", "sqlserver"},
        {"org.hsqldb.", "hsqldb"}, {"org.apache.derby.", "derby"}, {"org.sqlite.", "sqlite"}, {"com.ibm.db2.", "db2"},
    };

    private SqlDialects() {
    }

    /**
     * @param className the connection's or statement's class
     * @return its database's dialect, or null if the class isn't a driver's
     */
    public static String of(final String className) {
        for (final String[] driver : DRIVERS) {
            if (className.startsWith(driver[0])) {
                return driver[1];
            }
        }
        return null;
    }
}
