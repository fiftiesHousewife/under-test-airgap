package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.Target;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Under the local-start loop, and in the tests of a component written for testing, sends a JDBC connection to a
 * system's host and port to H2 standing in for it, however the application built the URL. The rules, one a line,
 * {@code <host> <port> <dialect>} and the database's schema file, if it has one (see {@link RedirectLines}), are in
 * {@code jdbc-redirects.txt} beside the report, written by the loop; the dialect's rules are the dialects module's,
 * then the project's own in {@code testing/airgap-dialects/<dialect>/}, then the schema. Any other URL is left to the
 * driver, and so to the network hooks. Loaded by the bootstrap class loader, like {@link Gate}.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own file and the project's own rules")
public final class JdbcRedirects {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final List<String> READ_BY = Arrays.asList("local-start", "test");
    private static volatile Map<String, Redirect> rules = Collections.emptyMap();

    private JdbcRedirects() {
    }

    /**
     * @param report the report's path
     * @param run the kind of JVM: rules are read only for {@code local-start}, and for {@code test}, where the airgap
     *     plugin puts a component written for testing's redirects beside the report
     * @param root the build's root, where the project's own dialect rules are
     */
    public static void open(final Path report, final String run, final String root) {
        final Path file = report.resolveSibling("jdbc-redirects.txt");
        if (!READ_BY.contains(run) || !Files.isRegularFile(file)) {
            return;
        }
        OWN_WORK.starts();
        try {
            rules = read(file, new File(root), report);
        } catch (IOException unread) {
            rules = Collections.emptyMap();
        } finally {
            OWN_WORK.ends();
        }
    }

    private static Map<String, Redirect> read(final Path file, final File root, final Path report)
            throws IOException {
        final Map<String, Redirect> read = new HashMap<>();
        for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            final String[] redirect = RedirectLines.read(line, root, report);
            if (redirect.length > 0) {
                final Dialect rules = Dialect.named(redirect[1], new File(root, "testing/airgap-dialects/"
                        + redirect[1])).withSchema(redirect[2] == null ? null : new File(redirect[2]))
                        .withStubs(stubsFile(redirect[3]));
                read.put(redirect[0], new Redirect(rules, redirect[3], redirect[4]));
            }
        }
        return read;
    }

    // The stubs' file, or null where there are none or they are on the class path, which Redirect reads
    private static File stubsFile(final String stubs) {
        return stubs == null || stubs.startsWith(RedirectLines.CLASS_PATH) ? null : new File(stubs);
    }

    /**
     * A driver is asked to connect.
     *
     * @param driver the driver asked, whose class loader loads H2 and which the stand-in acts as
     * @param url the URL it was given
     * @param info the user, password and other properties it was given
     * @return the stand-in's connection, or null to let the driver connect
     * @throws Exception what H2 throws, as the driver would
     */
    public static Object connect(final Object driver, final String url, final Properties info) throws Exception {
        final String[] hostAndDatabase = url == null || rules.isEmpty() ? new String[0]
                : JdbcUrls.addressAndDatabase(url);
        final Redirect redirect = hostAndDatabase.length == 0 ? null : rules.get(hostAndDatabase[0]);
        if (redirect == null) {
            return null;
        }
        OWN_WORK.starts();
        try {
            final ClassLoader loader = driver.getClass().getClassLoader();
            final Dialect dialect = redirect.rules(loader);
            final String database = redirect.databaseFor(hostAndDatabase[1]);
            record(JdbcUrls.headedFor(url, hostAndDatabase), dialect.urlFor(database));
            return StandInServers.served(new H2StandIns(loader, dialect).listeningTo(SqlRecord.LISTENER)
                    .asDriver(driver).connect(database, info), loader, dialect.urlFor(database));
        } finally {
            OWN_WORK.ends();
        }
    }

    // An unrecorded connection isn't made, as with every call the report couldn't hold.
    private static void record(final String headedFor, final String standIn) throws SQLException {
        final Decider decider = Gate.currentDecider();
        if (decider == null) {
            return;
        }
        try {
            decider.redirected(Target.ofDatabase(headedFor), standIn);
        } catch (IOException unreported) {
            throw new SQLException(headedFor + ": the airgap agent couldn't write this connection to its report",
                    unreported);
        }
    }

    /**
     * A vendor's data source is asked for a connection.
     *
     * @param source the data source
     * @return the stand-in's connection, or null to let the data source connect
     * @throws Exception what H2 throws, as the data source would
     */
    public static Object connectThrough(final Object source) throws Exception {
        if (rules.isEmpty()) {
            return null;
        }
        final String url;
        final Properties login;
        OWN_WORK.starts();
        try {
            url = DataSourceUrls.of(source);
            login = DataSourceUrls.login(source);
        } finally {
            OWN_WORK.ends();
        }
        return connect(source, url, login);
    }
}
