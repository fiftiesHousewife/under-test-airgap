package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Pattern;

/**
 * A real Postgres on this machine, from Zonky's embedded Postgres, in the C locale and UTC, so what it sorts and the
 * times it keeps don't depend on the machine; a new database in it for each corpus. What initdb and the server print
 * goes to this JVM's output, so one that fails to start says why. Needs shared memory, which some sandboxes refuse.
 */
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "A database name checked to be lower-case letters and underscores")
public final class RealPostgres implements AutoCloseable {

    private static final Pattern PLAIN = Pattern.compile("[a-z_]+");

    private final EmbeddedPostgres postgres;

    private RealPostgres(final EmbeddedPostgres postgres) {
        this.postgres = postgres;
    }

    /**
     * @return a Postgres, started
     * @throws IOException if it doesn't start
     */
    public static RealPostgres started() throws IOException {
        return new RealPostgres(EmbeddedPostgres.builder().setServerConfig("timezone", "UTC")
                .setLocaleConfig("locale", "C").setOutputRedirector(ProcessBuilder.Redirect.INHERIT)
                .setErrorRedirector(ProcessBuilder.Redirect.INHERIT).start());
    }

    /**
     * @param name the database's name, lower-case letters and underscores
     * @return a connection to a new, empty database of that name
     * @throws SQLException if it can't be made
     */
    public Connection newDatabase(final String name) throws SQLException {
        if (!PLAIN.matcher(name).matches()) {
            throw new SQLException("not a plain database name: " + name);
        }
        try (Connection admin = postgres.getPostgresDatabase().getConnection();
                Statement statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        }
        return DriverManager.getConnection(postgres.getJdbcUrl("postgres", name));
    }

    @Override
    public void close() throws IOException {
        postgres.close();
    }
}
