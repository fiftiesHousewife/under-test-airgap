package io.github.fiftieshousewife.airgap.localstart.settings;

/** The SQL dialect a system's database speaks, from its addresses: a JDBC scheme, or the usual port of a database. */
public final class Dialects {

    private static final String[][] SIGNS = {{"jdbc:postgresql:", "postgresql"}, {":5432", "postgresql"},
        {"jdbc:mysql:", "mysql"}, {"jdbc:mariadb:", "mysql"}, {":3306", "mysql"}, {"jdbc:oracle:", "oracle"},
        {":1521", "oracle"}, {"jdbc:sqlserver:", "sqlserver"}, {"jdbc:jtds:sqlserver:", "sqlserver"},
        {":1433", "sqlserver"}, {"jdbc:sybase:", "sybase"}, {"jdbc:jtds:sybase:", "sybase"}};

    private Dialects() {
    }

    /**
     * @param system a system from the settings
     * @return its database's dialect, postgresql, mysql, oracle, sqlserver or sybase, or null if its addresses name
     *     none; Sybase only by its URL, port 5000 being too common to tell it by
     */
    public static String of(final ExternalSystem system) {
        for (final String[] dialect : SIGNS) {
            if (system.getAddresses().stream().anyMatch(address -> names(address, dialect[0]))) {
                return dialect[1];
            }
        }
        return null;
    }

    // Whether the address begins with the dialect's JDBC scheme, or names its database's usual port
    private static boolean names(final String address, final String sign) {
        return address.startsWith(sign) || address.endsWith(sign) || address.contains(sign + "/");
    }
}
