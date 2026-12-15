package example.airgap.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.SuppressForbidden;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.Driver;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

// Run in a JVM of its own under the agent, with the local-start loop's redirects: asks each of a driver's entry
// points to connect to 192.0.2.1, and prints, a line each, whether the stand-in answered (redirected) or what the
// driver threw trying the network. Each driver and data source is made by its name and given its settings by its
// bean setters, as an application server or a pool does, and its connect called directly, never through
// DriverManager, whose other drivers would answer first.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Whatever a driver throws is printed, not handled")
public final class JdbcEntryPoints {

    private static final String HOST = "192.0.2.1";

    private JdbcEntryPoints() {
    }

    @SuppressForbidden("A program the test starts; the test reads what it prints, a line for each entry point")
    public static void main(final String... arguments) throws Exception {
        for (final Map.Entry<String, Callable> entry : entryPoints(arguments[0]).entrySet()) {
            System.out.println(entry.getKey() + "\t" + outcome(entry.getValue()));
        }
    }

    private static Map<String, Callable> entryPoints(final String driver) {
        final Map<String, Callable> points = new LinkedHashMap<>();
        if ("oracle".equals(driver)) {
            oracle(points);
        } else if ("sqlserver".equals(driver)) {
            sqlServer(points);
        } else {
            jtds(points);
        }
        return points;
    }

    private static void oracle(final Map<String, Callable> points) {
        points.put("driver", () -> driver("oracle.jdbc.OracleDriver",
                "jdbc:oracle:thin:scott/tiger@//" + HOST + ":1521/orders"));
        points.put("dataSource", () -> dataSource("oracle.jdbc.pool.OracleDataSource",
                "URL", "jdbc:oracle:thin:@//" + HOST + ":1521/orders"));
    }

    private static void sqlServer(final Map<String, Callable> points) {
        points.put("driver", () -> driver("com.microsoft.sqlserver.jdbc.SQLServerDriver",
                "jdbc:sqlserver://" + HOST + ":1433;databaseName=orders;encrypt=false;loginTimeout=1"));
        points.put("dataSource", () -> dataSource("com.microsoft.sqlserver.jdbc.SQLServerDataSource",
                "ServerName", HOST, "PortNumber", "1433", "DatabaseName", "orders", "Encrypt", "false"));
    }

    private static void jtds(final Map<String, Callable> points) {
        points.put("sqlServerDriver", () -> driver("net.sourceforge.jtds.jdbc.Driver",
                "jdbc:jtds:sqlserver://" + HOST + ":1433/orders"));
        points.put("sybaseDriver", () -> driver("net.sourceforge.jtds.jdbc.Driver",
                "jdbc:jtds:sybase://" + HOST + ":5000/orders"));
        points.put("dataSource", () -> dataSource("net.sourceforge.jtds.jdbcx.JtdsDataSource",
                "ServerName", HOST, "PortNumber", "1433", "DatabaseName", "orders"));
    }

    // "redirected" if the stand-in, H2, answered; otherwise what the driver threw
    private static String outcome(final Callable connecting) {
        try (Connection connection = connecting.call()) {
            return connection.getMetaData().getURL().startsWith("jdbc:h2:") ? "redirected"
                    : "connected to " + connection.getMetaData().getURL();
        } catch (Exception failed) {
            return "not redirected: " + rootOf(failed);
        }
    }

    // The innermost cause, past reflection's wrapping, named with its message
    private static String rootOf(final Throwable failed) {
        Throwable root = failed;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + ": " + root.getMessage();
    }

    private static Connection driver(final String name, final String url) throws Exception {
        final Properties login = new Properties();
        login.setProperty("user", "orders");
        login.setProperty("loginTimeout", "1");
        return ((Driver) Class.forName(name).getDeclaredConstructor().newInstance()).connect(url, login);
    }

    // A data source made by its name, each setting given by its setter, as name and value in turn
    private static Connection dataSource(final String name, final String... settings) throws Exception {
        final Object source = Class.forName(name).getDeclaredConstructor().newInstance();
        set(source, "User", "orders");
        for (int each = 0; each < settings.length; each += 2) {
            set(source, settings[each], settings[each + 1]);
        }
        source.getClass().getMethod("setLoginTimeout", int.class).invoke(source, 1);
        return (Connection) source.getClass().getMethod("getConnection").invoke(source);
    }

    // The setter of that name taking one value, given the text, or the number, or the truth it holds
    private static void set(final Object bean, final String setting, final String value)
            throws IllegalAccessException, InvocationTargetException {
        for (final Method method : bean.getClass().getMethods()) {
            if (method.getName().equals("set" + setting) && method.getParameterCount() == 1) {
                method.invoke(bean, valueFor(method.getParameterTypes()[0], value));
                return;
            }
        }
        throw new IllegalArgumentException("no setter for " + setting);
    }

    private static Object valueFor(final Class<?> type, final String value) {
        if (type == int.class) {
            return Integer.valueOf(value);
        }
        return type == boolean.class ? Boolean.valueOf(value) : value;
    }

    private interface Callable {
        Connection call() throws Exception;
    }
}
