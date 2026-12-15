package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.util.regex.Pattern;

// The host and port, lower-cased, and the database a JDBC URL of the form jdbc:<driver>://host:port/database names.
// A host or port left out is the driver's own default, as the driver takes it: jdbc:mysql:///bos is localhost:3306.
// Oracle's, Microsoft SQL Server's and jConnect's own forms are read by VendorUrls.
final class JdbcUrls {

    private static final String[][] PORTS = {{"jdbc:mysql:", "3306"}, {"jdbc:mariadb:", "3306"},
        {"jdbc:postgresql:", "5432"}};
    private static final Pattern PARAMETERS = Pattern.compile("[?;]");

    private JdbcUrls() {
    }

    // {host:port, database}, or nothing for a URL of another form
    static String[] addressAndDatabase(final String url) {
        final int start = url.indexOf("://");
        if (!url.startsWith("jdbc:") || start < 0) {
            return VendorUrls.addressAndDatabase(url);
        }
        final String rest = url.substring(start + 3);
        final int slash = rest.indexOf('/');
        if (slash < 0) {
            return VendorUrls.addressAndDatabase(url);
        }
        return new String[] {withDefaults(url, Ascii.lowerCase(rest.substring(0, slash))),
            PARAMETERS.split(rest.substring(slash + 1), 2)[0]};
    }

    // The database a URL was headed for, as jdbc:<driver>://host:port/database for every driver: made from the address
    // and the database's name alone, so it holds no user name, password or other property
    static String headedFor(final String url, final String... addressAndDatabase) {
        return "jdbc:" + Ascii.lowerCase(url.split(":", 3)[1]) + "://" + addressAndDatabase[0] + "/"
                + addressAndDatabase[1];
    }

    // The address, with the driver's default host and port where it leaves them out
    private static String withDefaults(final String url, final String address) {
        final String host = address.isEmpty() || address.startsWith(":") ? "localhost" + address : address;
        return host.contains(":") ? host : host + ":" + defaultPort(url);
    }

    private static String defaultPort(final String url) {
        for (final String[] port : PORTS) {
            if (url.startsWith(port[0])) {
                return port[1];
            }
        }
        return "";
    }
}
