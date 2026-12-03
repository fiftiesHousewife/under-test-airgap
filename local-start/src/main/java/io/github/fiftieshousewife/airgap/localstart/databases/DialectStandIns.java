package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Systems whose stand-in approach is {@link #APPROACH}: H2 in memory, flipped to the dialect of the database the
 * system's address names, by the agent's JDBC hook, however the application builds its URL, and so with no setting
 * written. The loop names each of the system's host and port addresses, with its dialect, in
 * {@code jdbc-redirects.txt} beside the start's report, where the agent reads them, with the file of its schema, if
 * it has one (see {@link SchemaFiles}); and puts H2 on the start's class
 * path where the application has none, fetched through the build's repositories and checked like the Postgres
 * stand-in's jars.
 */
public final class DialectStandIns {

    public static final String APPROACH = "h2-in-dialect";
    private static final String[][] DIALECTS = {{"jdbc:postgresql:", "postgresql"}, {":5432", "postgresql"},
        {"jdbc:mysql:", "mysql"}, {"jdbc:mariadb:", "mysql"}, {":3306", "mysql"}};

    private DialectStandIns() {
    }

    /**
     * @param settings the loop's settings
     * @param report the start's report, beside which the agent reads the redirects
     * @param schemas where each system's schema is, if it has one
     * @return whether any system stands in so
     * @throws IOException if the redirects can't be written, or a system names no dialect this module has
     */
    public static boolean writeRedirects(final LocalStartSettings settings, final File report,
            final SchemaFiles schemas) throws IOException {
        final List<String> lines = new ArrayList<>();
        for (final ExternalSystem system : settings.getSystems()) {
            if (APPROACH.equals(system.getApproach())) {
                lines.addAll(redirects(system, schemas.of(system)));
            }
        }
        final File file = new File(report.getParentFile(), "jdbc-redirects.txt");
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
        return !lines.isEmpty();
    }

    static List<String> redirects(final ExternalSystem system, final File schema) throws IOException {
        final String dialect = dialectOf(system);
        if (dialect == null) {
            throw new IOException("system '" + system.getId() + "' stands in with " + APPROACH + ", but its addresses"
                    + " name no database whose dialect H2 can stand in for: Postgres or MySQL, for now");
        }
        return linesFor(system.getAddresses(), dialect, schema);
    }

    // The redirect line for each address that names a host and port, each once
    private static List<String> linesFor(final List<String> addresses, final String dialect, final File schema) {
        final List<String> lines = new ArrayList<>();
        for (final String address : addresses) {
            final String line = lineFor(address, dialect, schema);
            if (line != null && !lines.contains(line)) {
                lines.add(line);
            }
        }
        return lines;
    }

    // The redirect line for one address, its host and port, the dialect and any schema file; null if it names neither
    private static String lineFor(final String address, final String dialect, final File schema) {
        final String hostAndPort = JdbcAddresses.hostAndPort(address);
        if (hostAndPort == null) {
            return null;
        }
        final String line = hostAndPort + " " + dialect;
        return schema == null ? line : line + " " + schema.getAbsolutePath();
    }

    /**
     * @param system a system
     * @return the dialect of the database its addresses name, by a JDBC URL's scheme or the database's usual port, or
     *     null if they name none H2 can stand in for
     */
    public static String dialectOf(final ExternalSystem system) {
        for (final String[] dialect : DIALECTS) {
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

    /**
     * @param command the start's command, with {@code -cp} and its class path
     * @param libraries how the build fetches H2
     * @return the command with H2 on its class path, unless the class path has it already
     * @throws IOException if H2 can't be fetched, or its jar isn't the one the loop was built with
     */
    public static List<String> withH2(final List<String> command, final ServerLibraries libraries)
            throws IOException {
        final int classPath = H2Jars.classPathAt(command);
        if (classPath < 0 || !H2Jars.onClassPath(command.get(classPath)).isEmpty()) {
            return command;
        }
        final List<String> changed = new ArrayList<>(command);
        final StringBuilder path = new StringBuilder(command.get(classPath));
        H2Jars.fetched(libraries).forEach(jar -> path.append(File.pathSeparator).append(jar.getAbsolutePath()));
        changed.set(classPath, path.toString());
        return changed;
    }
}
