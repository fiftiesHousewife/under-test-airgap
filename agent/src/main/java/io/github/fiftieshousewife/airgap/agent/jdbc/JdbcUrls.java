package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.text.Ascii;

// The host and port, lower-cased, and the database a JDBC URL of the form jdbc:<driver>://host:port/database names.
final class JdbcUrls {

    private JdbcUrls() {
    }

    // {host:port, database}, or nothing for a URL of another form
    static String[] addressAndDatabase(final String url) {
        final int start = url.indexOf("://");
        if (!url.startsWith("jdbc:") || start < 0) {
            return new String[0];
        }
        final String rest = url.substring(start + 3);
        final int slash = rest.indexOf('/');
        if (slash < 0) {
            return new String[0];
        }
        return new String[] {Ascii.lowerCase(rest.substring(0, slash)),
            rest.substring(slash + 1).split("[?;]", 2)[0]};
    }
}
