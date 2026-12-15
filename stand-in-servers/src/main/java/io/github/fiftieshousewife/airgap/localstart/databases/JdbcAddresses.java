package io.github.fiftieshousewife.airgap.localstart.databases;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The host and port a system's address names, lower-cased: host:port, or a JDBC URL's, with the driver's default host
// and port where the URL leaves them out, as the driver takes them (jdbc:mysql:///bos is localhost 3306), as the agent
// reads the URLs it is sent: Oracle's @//host:port/service and @host:port:SID, and jConnect's Tds:host:port, among
// them.
final class JdbcAddresses {

    private static final Pattern HOST_AND_PORT = Pattern.compile("(?i)(?:^|//|@|tds:)([A-Za-z0-9.-]+):(\\d+)");
    private static final Pattern LEFT_OUT = Pattern.compile("^jdbc:([a-z]+)://([A-Za-z0-9.-]*)(?::(\\d*))?/");
    private static final String[][] PORTS = {{"mysql", "3306"}, {"mariadb", "3306"}, {"postgresql", "5432"}};

    private JdbcAddresses() {
    }

    // "host port", or null if the address names neither
    static String hostAndPort(final String address) {
        final Matcher found = HOST_AND_PORT.matcher(address);
        if (found.find()) {
            return found.group(1).toLowerCase(Locale.ROOT) + " " + found.group(2);
        }
        final Matcher url = LEFT_OUT.matcher(address);
        return url.find() ? orDefault(url.group(2), "localhost").toLowerCase(Locale.ROOT) + " "
                + orDefault(url.group(3), defaultPort(url.group(1))) : null;
    }

    private static String orDefault(final String given, final String otherwise) {
        return given == null || given.isEmpty() ? otherwise : given;
    }

    private static String defaultPort(final String driver) {
        for (final String[] port : PORTS) {
            if (port[0].equals(driver)) {
                return port[1];
            }
        }
        return "";
    }
}
