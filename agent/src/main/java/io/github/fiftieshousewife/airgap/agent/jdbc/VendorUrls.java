package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The host and port, lower-cased, and the database of the URLs whose form isn't jdbc:<driver>://host:port/database:
// Oracle's thin driver (@//host:port/service, @host:port:SID, @host:port/service, and a TNS descriptor's first HOST and
// PORT with its SERVICE_NAME or SID), Microsoft's SQL Server driver (//host[\instance][:port] or serverName, with
// databaseName or database among its ;-separated properties) and SAP's jConnect (Tds:host:port[/database]). A port left
// out is the driver's default: 1521 for Oracle, 1433 for SQL Server; jConnect names no default, so its port is
// needed; an Oracle alias that tnsnames.ora resolves names no host, so is left to the hook on sockets. The database,
// when none is named, is "default"; any character H2 wouldn't take in a database's name is "_".
// A stopgap until the address reader the conformance plan describes replaces it.
@SuppressFBWarnings(value = "REDOS",
        justification = "Each pattern reads one URL the application itself gave its driver, once a connection")
final class VendorUrls {

    private static final Pattern ORACLE_THIN = Pattern.compile(
            "(?i)^jdbc:oracle:thin:[^@]*@(?://)?([^:/?()\\s]+)(?::(\\d+))?(?:[:/]([^?:/\\s]+))?.*$");
    private static final Pattern TNS_HOST = Pattern.compile("(?i)\\(\\s*HOST\\s*=\\s*([^)\\s]+)\\s*\\)");
    private static final Pattern TNS_PORT = Pattern.compile("(?i)\\(\\s*PORT\\s*=\\s*(\\d+)\\s*\\)");
    private static final Pattern TNS_NAME = Pattern.compile(
            "(?i)\\(\\s*(?:SERVICE_NAME|SID)\\s*=\\s*([^)\\s]+)\\s*\\)");
    private static final Pattern SQL_SERVER = Pattern.compile(
            "(?i)^jdbc:sqlserver://([^;:\\\\]*)(?:\\\\[^;:]*)?(?::(\\d+))?(;.*)?$");
    private static final Pattern JCONNECT = Pattern.compile("(?i)^jdbc:sybase:tds:([^:/?]+):(\\d+)(?:/([^?;]+))?.*$");
    private static final Pattern NOT_IN_A_NAME = Pattern.compile("[^A-Za-z0-9_]");

    private VendorUrls() {
    }

    // {host:port, database}, or nothing for a URL of no form read here
    static String[] addressAndDatabase(final String url) {
        if (Ascii.lowerCase(url).startsWith("jdbc:oracle:thin:")) {
            return url.contains("(") ? tns(url) : oracle(url);
        }
        if (Ascii.lowerCase(url).startsWith("jdbc:sqlserver:")) {
            return sqlServer(url);
        }
        return found(JCONNECT.matcher(url), "");
    }

    // @host alone is an alias tnsnames.ora resolves, which names no host here
    private static String[] oracle(final String url) {
        final Matcher matched = ORACLE_THIN.matcher(url);
        final boolean alias = matched.matches() && !url.contains("@//") && matched.group(2) == null
                && matched.group(3) == null;
        return alias ? new String[0] : found(matched, "1521");
    }

    // A TNS descriptor's first HOST and PORT, and its SERVICE_NAME or SID
    private static String[] tns(final String url) {
        final Matcher host = TNS_HOST.matcher(url);
        if (!host.find()) {
            return new String[0];
        }
        final Matcher port = TNS_PORT.matcher(url);
        final Matcher name = TNS_NAME.matcher(url);
        return of(host.group(1), port.find() ? port.group(1) : "1521", name.find() ? name.group(1) : null);
    }

    private static String[] sqlServer(final String url) {
        final Matcher matched = SQL_SERVER.matcher(url);
        if (!matched.matches()) {
            return new String[0];
        }
        final String properties = matched.group(3) == null ? "" : matched.group(3);
        final String host = matched.group(1).isEmpty() ? property(properties, "servername") : matched.group(1);
        final String port = or(matched.group(2), or(property(properties, "portnumber"), "1433"));
        return host == null ? new String[0]
                : of(host, port, or(property(properties, "databasename"), property(properties, "database")));
    }

    private static String or(final String value, final String otherwise) {
        return value == null ? otherwise : value;
    }

    // The value of a ;-separated property, its name, given in lower case, in any case; or null
    private static String property(final String properties, final String name) {
        for (final String each : properties.split(";")) {
            final int equals = each.indexOf('=');
            if (equals > 0 && Ascii.lowerCase(each.substring(0, equals).trim()).equals(name)) {
                return each.substring(equals + 1).trim();
            }
        }
        return null;
    }

    private static String[] found(final Matcher matched, final String defaultPort) {
        if (!matched.matches()) {
            return new String[0];
        }
        final String port = matched.group(2) == null ? defaultPort : matched.group(2);
        return port.isEmpty() ? new String[0] : of(matched.group(1), port, matched.group(3));
    }

    private static String[] of(final String host, final String port, final String database) {
        final String name = database == null || database.isEmpty() ? "default" : database;
        return new String[] {Ascii.lowerCase(host) + ":" + port, NOT_IN_A_NAME.matcher(name).replaceAll("_")};
    }
}
