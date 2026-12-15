package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import example.airgap.jdbc.JdbcEntryPoints;
import example.airgap.jdbc.StandInServing;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// Under the local-start loop, each of a driver's entry points reaches the redirect to a database's stand-in: its own
// connect, with its own form of URL, and its data source, set up by setters as a server or a pool does, which reaches
// the network by a way of its own (Oracle's through a connect taking three arguments, Microsoft's and jTDS's past
// their drivers altogether) and so is hooked at its getConnection.
// In a local start, each database standing in is served by an H2 TCP server, which accepts only the key made for the
// run as the database's name, so the explorer can read and make rows from its own JVM; a test run starts none.
// Measured in a JVM of its own under the agent, every address 192.0.2.1, so a connection not redirected is refused.
@Timeout(value = 120, unit = TimeUnit.SECONDS)
class JdbcEntryPointsTest {

    // What each entry point of the driver did, a line each
    private static String run(final Path folder, final String driver) throws IOException, InterruptedException {
        return run(folder, driver, Arrays.asList("192.0.2.1 1521 postgresql", "192.0.2.1 1433 postgresql",
                "192.0.2.1 5000 postgresql"));
    }

    private static String run(final Path folder, final String driver, final List<String> redirects)
            throws IOException, InterruptedException {
        Files.write(folder.resolve("jdbc-redirects.txt"), redirects, StandardCharsets.UTF_8);
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=report="
                + folder.resolve("calls.jsonl") + ";run=local-start;root=" + folder + ";project=example.airgap.", "-cp",
                System.getProperty("java.class.path"), JdbcEntryPoints.class.getName(), driver).output;
    }

    @Test
    void oraclesDriverAndDataSourceAreRedirected(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "oracle")).contains("driver\tredirected", "dataSource\tredirected");
    }

    @Test
    void eachRedirectedConnectionIsReportedWithNoPassword(@TempDir final Path folder)
            throws IOException, InterruptedException {
        run(folder, "oracle");

        assertThat(new String(Files.readAllBytes(folder.resolve("calls.jsonl")), StandardCharsets.UTF_8))
                .contains("{\"kind\":\"database\",\"target\":\"jdbc:oracle://192.0.2.1:1521/orders\","
                        + "\"outcome\":\"redirected\",\"redirected_to\":\"jdbc:h2:mem:orders;MODE=PostgreSQL")
                .doesNotContain("tiger");
    }

    @Test
    void aRedirectSendsEachConnectionToTheDatabaseItNamesWithItsStubsFromTheClassPath(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String output = run(folder, "oracle", Collections.singletonList(
                "192.0.2.1 1521 postgresql database=billing stubs=classpath:airgap/billing/stubs.txt"));
        assertAll(
                () -> assertThat(output).contains("driver\tredirected", "dataSource\tredirected"),
                () -> assertThat(new String(Files.readAllBytes(folder.resolve("calls.jsonl")), StandardCharsets.UTF_8))
                        .contains("\"redirected_to\":\"jdbc:h2:mem:billing;MODE=PostgreSQL")
                        .doesNotContain("jdbc:h2:mem:orders"));
    }

    @Test
    void sqlServersDriverAndDataSourceAreRedirected(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "sqlserver")).contains("driver\tredirected", "dataSource\tredirected");
    }

    @Test
    void jtdsDriverAndDataSourceAreRedirected(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "jtds")).contains("sqlServerDriver\tredirected", "sybaseDriver\tredirected",
                "dataSource\tredirected");
    }

    private static String served(final Path folder, final String run) throws IOException, InterruptedException {
        Files.write(folder.resolve("jdbc-redirects.txt"), Collections.singletonList("192.0.2.1 5432 postgresql"),
                StandardCharsets.UTF_8);
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=report="
                + folder.resolve("calls.jsonl") + ";run=" + run + ";root=" + folder + ";project=example.airgap.",
                "-cp", System.getProperty("java.class.path"), StandInServing.class.getName(),
                folder.resolve("calls-h2-servers.jsonl").toString()).output;
    }

    @Test
    @Tag("no-sandbox")
    void aLocalStartServesEachStandInDatabaseUnderItsKeyAlone(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String output = served(folder, "local-start");
        assertAll(
                () -> assertThat(output).contains("by key\trows 0", "by name\terror 28000"),
                () -> assertThat(new String(Files.readAllBytes(folder.resolve("calls-h2-servers.jsonl")),
                        StandardCharsets.UTF_8)).containsPattern("\"h2_jar\":\"[^\"]*h2-[^\"]*\\.jar\""));
    }

    @Test
    @Tag("no-sandbox")
    void aTestRunStartsNoServer(@TempDir final Path folder) throws IOException, InterruptedException {
        final String output = served(folder, "test");
        assertAll(
                () -> assertThat(folder.resolve("calls-h2-servers.jsonl")).doesNotExist(),
                () -> assertThat(output).doesNotContain("rows"));
    }
}
