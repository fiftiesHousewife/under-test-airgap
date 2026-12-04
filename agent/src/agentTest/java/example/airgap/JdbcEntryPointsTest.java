package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// Under the local-start loop, which of each driver's entry points the redirect to a database's stand-in reaches,
// today: each driver's own connect, with its own form of URL, does; none of their data sources does, each reaching
// the network by a way of its own (Oracle's through a connect taking three arguments, Microsoft's and jTDS's past
// their drivers altogether), which the agent then refuses.
// Measured in a JVM of its own under the agent, every address 192.0.2.1, so a connection not redirected is refused.
@Timeout(value = 120, unit = TimeUnit.SECONDS)
class JdbcEntryPointsTest {

    // What each entry point of the driver did, a line each
    private static String run(final Path folder, final String driver) throws IOException, InterruptedException {
        Files.write(folder.resolve("jdbc-redirects.txt"), Arrays.asList("192.0.2.1 1521 postgresql",
                "192.0.2.1 1433 postgresql", "192.0.2.1 5000 postgresql"), StandardCharsets.UTF_8);
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=report="
                + folder.resolve("calls.jsonl") + ";run=local-start;root=" + folder + ";project=example.airgap.", "-cp",
                System.getProperty("java.class.path"), JdbcEntryPoints.class.getName(), driver).output;
    }

    @Test
    void oraclesDriverIsRedirectedAndItsDataSourceIsNotToday(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "oracle")).contains("driver\tredirected", "dataSource\tnot redirected");
    }

    @Test
    void sqlServersDriverIsRedirectedAndItsDataSourceIsNotToday(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "sqlserver")).contains("driver\tredirected", "dataSource\tnot redirected");
    }

    @Test
    void jtdsDriverIsRedirectedAndItsDataSourceIsNotToday(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(run(folder, "jtds")).contains("sqlServerDriver\tredirected", "sybaseDriver\tredirected",
                "dataSource\tnot redirected");
    }
}
