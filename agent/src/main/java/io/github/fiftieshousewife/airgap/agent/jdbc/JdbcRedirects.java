package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.H2StandIns;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.util.Map;
import java.util.Properties;

/**
 * Under the local-start loop, sends a JDBC connection to a system's host and port to H2 standing in for it, however
 * the application built the URL. The rules, one a line, {@code <host> <port> <dialect>}, are in
 * {@code jdbc-redirects.txt} beside the report, written by the loop; the dialect's rules are the dialects module's,
 * then the project's own in {@code testing/airgap-dialects/<dialect>/}. Any other URL is left to the driver, and so to
 * the network hooks. Loaded by the bootstrap class loader, like {@link Gate}.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own file and the project's own rules")
public final class JdbcRedirects {

    private static final String LOCAL_START = "local-start";
    private static volatile Map<String, Dialect> rules = Collections.emptyMap();

    private JdbcRedirects() {
    }

    /**
     * @param report the report's path
     * @param run the kind of JVM: rules are read only for {@code local-start}
     * @param root the build's root, where the project's own dialect rules are
     */
    public static void open(final Path report, final String run, final String root) {
        final Path file = report.resolveSibling("jdbc-redirects.txt");
        if (!LOCAL_START.equals(run) || !Files.isRegularFile(file)) {
            return;
        }
        Gate.decidingStarts();
        try {
            rules = read(file, new File(root, "testing/airgap-dialects"));
        } catch (IOException unread) {
            rules = Collections.emptyMap();
        } finally {
            Gate.decidingEnds();
        }
    }

    private static Map<String, Dialect> read(final Path file, final File projectRules) throws IOException {
        final Map<String, Dialect> read = new HashMap<>();
        for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            final String[] parts = line.trim().split("\\s+");
            if (parts.length == 3 && !line.startsWith("#")) {
                read.put(Ascii.lowerCase(parts[0]) + ":" + parts[1],
                        Dialect.named(parts[2], new File(projectRules, parts[2])));
            }
        }
        return read;
    }

    /**
     * A driver is asked to connect.
     *
     * @param driver the driver
     * @param url the URL it was given
     * @param info the user, password and other properties it was given
     * @return the stand-in's connection, or null to let the driver connect
     * @throws Exception what H2 throws, as the driver would
     */
    public static Object connect(final Object driver, final String url, final Properties info) throws Exception {
        final String[] hostAndDatabase = url == null || rules.isEmpty() ? new String[0]
                : JdbcUrls.addressAndDatabase(url);
        final Dialect dialect = hostAndDatabase.length == 0 ? null : rules.get(hostAndDatabase[0]);
        if (dialect == null) {
            return null;
        }
        Gate.decidingStarts();
        try {
            return new H2StandIns(driver.getClass().getClassLoader(), dialect).listeningTo(SqlRecord.LISTENER)
                    .connect(hostAndDatabase[1], info);
        } finally {
            Gate.decidingEnds();
        }
    }
}
