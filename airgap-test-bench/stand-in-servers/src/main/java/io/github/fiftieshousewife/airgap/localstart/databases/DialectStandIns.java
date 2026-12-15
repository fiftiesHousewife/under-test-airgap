package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Systems whose stand-in approach is {@link #APPROACH}: H2 in memory, in the dialect of the database the
 * system's address names, by the agent's JDBC hook, however the application builds its URL, and so with no setting
 * written. The loop names each of the system's host and port addresses, with its dialect, in
 * {@code jdbc-redirects.txt} beside the start's report, where the agent reads them, with the file of its schema, if
 * it has one (see {@link SchemaFiles}), and of its procedures' stubs, if it has any (see {@link ProcedureStubs}),
 * after {@code stubs=}; and puts H2 on the start's class
 * path where the application has none, fetched through the build's repositories and checked like the Postgres
 * stand-in's jars.
 */
public final class DialectStandIns {

    public static final String APPROACH = "h2-in-dialect";
    private static final String STAND_IN_HOSTS = ".airgap.invalid";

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
                final File stubs = ProcedureStubs.write(schemas.fixtures(), report.getParentFile(), system);
                lines.addAll(withStubs(withTheStandInsHost(system, redirects(system, schemas.of(system))), stubs));
            }
        }
        final File file = new File(report.getParentFile(), "jdbc-redirects.txt");
        TextFiles.write(file, lines);
        return !lines.isEmpty();
    }

    /**
     * The loop's redirect lines, one for each host and port; a component's tests use them too, with the stand-in's
     * own host.
     *
     * @param system a database H2 stands in for in its dialect
     * @param schema its schema file, or null
     * @return {@code host port dialect}, then the schema file if there is one
     * @throws IOException if its addresses name no dialect this module has
     */
    public static List<String> redirects(final ExternalSystem system, final File schema) throws IOException {
        final String dialect = Dialects.of(system);
        if (dialect == null) {
            throw new IOException("system '" + system.getId() + "' stands in with " + APPROACH + ", but its addresses"
                    + " name no database whose dialect H2 can stand in for: Postgres, MySQL, Oracle, SQL Server or"
                    + " Sybase");
        }
        return linesFor(system.getAddresses(), dialect, schema);
    }

    /**
     * @param system a database
     * @return the host and port each of its addresses names, as {@code host port}, each once
     */
    public static List<String> hostsAndPorts(final ExternalSystem system) {
        return system.getAddresses().stream().map(JdbcAddresses::hostAndPort).filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
    }

    /**
     * @param system a database
     * @return the stand-in's own host name, {@code <system>.airgap.invalid}, which never resolves
     */
    public static String standInHost(final ExternalSystem system) {
        return system.getId() + STAND_IN_HOSTS;
    }

    // Each line, and each again with the stand-in's own host, which the settings of a component written for testing
    // name, so a start given those settings reaches the same databases
    private static List<String> withTheStandInsHost(final ExternalSystem system, final List<String> lines) {
        final List<String> all = new ArrayList<>(lines);
        lines.stream().map(line -> standInHost(system) + line.substring(line.indexOf(' ')))
                .filter(line -> !all.contains(line)).forEach(all::add);
        return all;
    }

    // The lines, each naming the system's procedures' stubs at its end, if it has any
    static List<String> withStubs(final List<String> lines, final File stubs) {
        return stubs == null ? lines : lines.stream().map(line -> line + " stubs=" + stubs.getAbsolutePath())
                .collect(Collectors.toList());
    }

    // The redirect line for each address that names a host and port, each once
    private static List<String> linesFor(final List<String> addresses, final String dialect, final File schema) {
        return addresses.stream().map(address -> lineFor(address, dialect, schema)).filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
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
     * @param command the start's command, with {@code -cp} and its class path
     * @param libraries how the build fetches H2
     * @return the command with H2 on its class path, unless the class path has it already
     * @throws IOException if H2 can't be fetched, or its jar isn't the one the loop was built with
     */
    public static List<String> withH2(final List<String> command, final ServerLibraries libraries)
            throws IOException {
        final int classPath = H2Jars.classPathAt(command);
        final String given = classPath < 0 ? null : command.get(classPath);
        if (given == null || !H2Jars.onClassPath(given).isEmpty()) {
            return command;
        }
        final List<String> changed = new ArrayList<>(command);
        final StringBuilder path = new StringBuilder(given);
        H2Jars.fetched(libraries).forEach(jar -> path.append(File.pathSeparator).append(jar.getAbsolutePath()));
        changed.set(classPath, path.toString());
        return changed;
    }
}
