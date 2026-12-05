package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

/**
 * A Postgres server for the loop's starts, run in a JVM of its own on Zonky's embedded Postgres and its binaries for
 * this machine. Postgres is a program of its own, not under the agent, so the application never gets a superuser,
 * which could start programs ({@code COPY ... TO PROGRAM}) or write files the agent never sees: it gets
 * {@link #USER}, which owns its databases and nothing else, with a random password, and the server takes connections
 * only from this machine, over TCP, with that password, and no Unix socket. Its binaries and data are in the folder
 * named, not the shared temporary folder. What initdb and the server print goes where this JVM's output does, the
 * loop's log of it, so a server that fails to start says why there. It writes its port, user and password to
 * {@code server.properties} in its folder.
 * Before each start, the loop asks, on its input, for a database made fresh: the user's tables dropped and the
 * system's schema made, so every start begins on the same data. It stops, removing its data, when its input ends, as
 * it does when the loop that started it ends. Named, not referred to, by {@link DatabaseServers}, since it needs
 * Zonky's classes, which the loop fetches only when needed.
 */
public final class PostgresServer {

    static final String USER = "airgap";
    static final String SERVER_FILE = "server.properties";
    static final String FRESH_FILE = "fresh.txt";
    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z0-9_-]+");
    private static final String PASSWORD_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final int PASSWORD_LENGTH = 32;

    private PostgresServer() {
    }

    /**
     * @param arguments the server's folder, then each database to make
     * @throws IOException if the server can't start, or its file can't be written
     * @throws SQLException if its user or a database can't be made
     * @throws InterruptedException if it is stopped while removing a segment a killed server left
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder, in the build folder")
    public static void main(final String... arguments) throws IOException, SQLException, InterruptedException {
        final File folder = new File(arguments[0]);
        LeftSegment.removedFor(new File(folder, "data/postmaster.pid"));
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder()
                .setOverrideWorkingDirectory(new File(folder, "bin")).setDataDirectory(new File(folder, "data"))
                .setCleanDataDirectory(true).setServerConfig("listen_addresses", "localhost")
                .setServerConfig("unix_socket_directories", "")
                .setOutputRedirector(ProcessBuilder.Redirect.INHERIT)
                .setErrorRedirector(ProcessBuilder.Redirect.INHERIT).start()) {
            final String password = lockDown(postgres, folder, Arrays.asList(arguments).subList(1, arguments.length));
            written(new File(folder, SERVER_FILE).toPath(), "port=" + postgres.getPort() + "\nuser=" + USER
                    + "\npassword=" + password + "\n");
            final String server = "jdbc:postgresql://localhost:" + postgres.getPort() + "/";
            freshUntilInputEnds(System.in, folder, (database, schema) -> fresh(server + database, password, schema));
        }
    }

    // Makes the user, with a new password, which it returns, and its databases, as the superuser, then lets only that
    // user in, with its password: from here on the superuser, trusted until now, can't connect at all
    @SuppressFBWarnings(value = {"SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_INJECTION_JDBC"},
            justification = "Database names from the build's own settings, checked to be plain names; the password"
                    + " is made here, of letters and digits")
    private static String lockDown(final EmbeddedPostgres postgres, final File folder, final List<String> databases)
            throws SQLException, IOException {
        final String password = password();
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("create role " + USER + " login password '" + password + "'");
            for (final String database : databases) {
                if (!PLAIN_NAME.matcher(database).matches()) {
                    throw new SQLException("not a plain database name: " + database);
                }
                statement.execute("create database \"" + database + "\" owner " + USER);
            }
            written(new File(folder, "data/pg_hba.conf").toPath(), "host all " + USER + " 127.0.0.1/32 scram-sha-256\n"
                    + "host all " + USER + " ::1/128 scram-sha-256\n");
            statement.execute("select pg_reload_conf()");
        }
        return password;
    }

    private static String password() {
        final SecureRandom random = new SecureRandom();
        final StringBuilder password = new StringBuilder();
        for (int each = 0; each < PASSWORD_LENGTH; each++) {
            password.append(PASSWORD_LETTERS.charAt(random.nextInt(PASSWORD_LETTERS.length())));
        }
        return password.toString();
    }

    // Written whole, so a reader never sees half of it
    private static void written(final Path file, final String text) throws IOException {
        final Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.write(part, text.getBytes(StandardCharsets.UTF_8));
        Files.move(part, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    // Each line of input asks for a database made fresh: "<database>\t<schema file, or nothing>". The user's objects
    // in it are dropped, and the schema file run as that user; FRESH_FILE then says how many were done, and why the
    // last failed, if it did
    private static void freshUntilInputEnds(final InputStream input, final File folder,
            final BiFunction<String, String, String> fresh) throws IOException {
        final BufferedReader lines = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        int done = 0;
        for (String line = lines.readLine(); line != null; line = lines.readLine()) {
            final String[] asked = line.split("\t", 2);
            done++;
            written(new File(folder, FRESH_FILE).toPath(), done + "\n" + fresh.apply(asked[0],
                    asked.length > 1 ? asked[1] : ""));
        }
    }

    // Why the database couldn't be made fresh, or nothing
    @SuppressFBWarnings(value = {"SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_INJECTION_JDBC", "PATH_TRAVERSAL_IN"},
            justification = "The schema the build keeps or the loop inferred, run as the application's own user")
    private static String fresh(final String address, final String password, final String schema) {
        try (Connection connection = DriverManager.getConnection(address, USER, password);
                Statement statement = connection.createStatement()) {
            statement.execute("drop owned by " + USER);
            if (!schema.isEmpty()) {
                statement.execute(new String(Files.readAllBytes(Paths.get(schema)), StandardCharsets.UTF_8));
            }
            return "";
        } catch (SQLException | IOException failed) {
            return failed.getMessage();
        }
    }
}
