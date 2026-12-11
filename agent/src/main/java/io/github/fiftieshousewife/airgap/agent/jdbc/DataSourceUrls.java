package io.github.fiftieshousewife.airgap.agent.jdbc;

import java.lang.reflect.Method;
import java.util.Properties;

// The URL a vendor's data source connects to, read from its own getters: one written in its driver's form from the
// server, port and database it was given by setters, as an application server or a pool configures it, or else the URL
// it was given (Microsoft's answers a URL naming no server when set by setters); and the user it logs in as.
// Oracle's (oracle.jdbc.pool.OracleDataSource), Microsoft's (com.microsoft.sqlserver.jdbc.SQLServerDataSource) and
// jTDS's (net.sourceforge.jtds.jdbcx.JtdsDataSource, its server type 2 being Sybase); null for any other, or one
// naming no server.
final class DataSourceUrls {

    private DataSourceUrls() {
    }

    static String of(final Object source) {
        final String server = text(source, "getServerName");
        if (server != null && !server.isEmpty()) {
            return written(source, server, text(source, "getPortNumber"));
        }
        return text(source, "getURL");
    }

    // The user it logs in as, as a driver is given it; never its password, which the stand-in needs not
    static Properties login(final Object source) {
        final Properties login = new Properties();
        final String user = text(source, "getUser");
        if (user != null) {
            login.setProperty("user", user);
        }
        return login;
    }

    // The URL in the data source's driver's own form
    private static String written(final Object source, final String server, final String port) {
        final String name = source.getClass().getName();
        final String database = text(source, "getDatabaseName");
        if (name.startsWith("oracle.")) {
            final String service = text(source, "getServiceName");
            return "jdbc:oracle:thin:@//" + server + ":" + port + "/" + (service == null ? database : service);
        }
        if (name.startsWith("com.microsoft.")) {
            return "jdbc:sqlserver://" + server + ":" + port + ";databaseName=" + database;
        }
        return "jdbc:jtds:" + ("2".equals(text(source, "getServerType")) ? "sybase" : "sqlserver") + "://" + server
                + ":" + port + "/" + database;
    }

    // What a public getter taking nothing answers, as text, or null if there is none or it can't say
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    private static String text(final Object source, final String getter) {
        try {
            final Method method = source.getClass().getMethod(getter);
            final Object value = method.invoke(source);
            return value == null ? null : value.toString();
        } catch (ReflectiveOperationException | RuntimeException none) {
            return null;
        }
    }
}
