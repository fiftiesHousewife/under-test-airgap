package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// With a baseline, the calls a project is known to make go ahead and are reported, and only new ones are refused. Every
// run writes the baseline of its calls, with the build's root and the home folder written for every machine.
class BaselineTest {

    private final RecordedCalls recorded = new RecordedCalls();

    private static Target remote(final String host, final int port) {
        return Target.ofAddress(InetSocketAddress.createUnresolved(host, port));
    }

    @Test
    void writesEachKindAndTargetOnceWithTheRootAndHomeForEveryMachine(@TempDir final Path root) {
        final Baseline baseline = new Baseline(Collections.<String>emptySet(), root.toString());
        final String home = System.getProperty("user.home");
        final String report = "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\",\"outcome\":\"refused\"}\n"
                + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\",\"outcome\":\"refused\"}\n"
                + "{\"kind\":\"file-read\",\"target\":\"" + root.resolve("local.env") + "\",\"outcome\":\"refused\"}\n"
                + "{\"kind\":\"file-read\",\"target\":\"" + home + "/.aws/credentials\",\"outcome\":\"reported\"}\n"
                + "not a call\n";

        assertThat(baseline.of(report)).isEqualTo("{\"baseline\":[\n"
                + "{\"kind\":\"file-read\",\"target\":\"$ROOT/local.env\"},\n"
                + "{\"kind\":\"file-read\",\"target\":\"~/.aws/credentials\"},\n"
                + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}\n]}\n");
    }

    @Test
    void allowsWhatTheBaselineListsAndRefusesWhatsNew(@TempDir final Path root) throws IOException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve(Baseline.FILE), ("{\"baseline\":[\n"
                + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"},\n"
                + "{\"kind\":\"file-read\",\"target\":\"$ROOT/local.env\"}\n]}\n").getBytes(StandardCharsets.UTF_8));
        final Decider decider = recorded.decider("root=" + root);

        assertAll(
                () -> assertThat(decider.decide(Kind.TCP, remote("db.example.invalid", 5432), CallContext.NONE))
                        .isNull(),
                () -> assertThat(decider.decide(Kind.FILE_READ, Target.ofFile(root.resolve("local.env").toString()),
                        CallContext.NONE)).isNull(),
                () -> assertThat(decider.decide(Kind.TCP, remote("new.example.invalid", 443), CallContext.NONE))
                        .isInstanceOf(UnknownHostException.class),
                () -> assertThat(recorded.calls()).extracting(Call::getAllowedBy)
                        .containsExactly("baseline", "baseline", null),
                () -> assertThat(recorded.schemaProblems()).isEmpty());
    }

    @Test
    void leavesOutCallsSomethingElseAllowedAndNeverListsAnExitOrAWrite(@TempDir final Path root) throws IOException {
        final Baseline written = new Baseline(Collections.<String>emptySet(), root.toString());
        final String report = "{\"kind\":\"tcp\",\"target\":\"wiremock.test:8089\",\"outcome\":\"allowed\","
                + "\"allowed_by\":\"test\"}\n"
                + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\",\"outcome\":\"allowed\","
                + "\"allowed_by\":\"baseline\"}\n"
                + "{\"kind\":\"exit\",\"target\":\"exit(1)\",\"outcome\":\"refused\"}\n";
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve(Baseline.FILE), "{\"baseline\":[\n{\"kind\":\"exit\",\"target\":\"exit(1)\"}\n]}\n"
                .getBytes(StandardCharsets.UTF_8));

        assertAll(
                () -> assertThat(written.of(report)).isEqualTo("{\"baseline\":[\n"
                        + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}\n]}\n"),
                () -> assertThat(Baseline.find(root.toString()).contains(Kind.EXIT, Target.ofExit("exit", 1)))
                        .isFalse());
    }

    @Test
    void countsForNothingInAStartByTheTestBenchLoopSoTheCallIsRefused(@TempDir final Path root) throws IOException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve(Baseline.FILE), ("{\"baseline\":[\n"
                + "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}\n]}\n").getBytes(StandardCharsets.UTF_8));
        final Decider decider = recorded.decider("root=" + root + ";run=test-bench");

        assertThat(decider.decide(Kind.TCP, remote("db.example.invalid", 5432), CallContext.NONE))
                .isInstanceOf(UnknownHostException.class);
    }

    @Test
    void listsNothingWithoutABaselineOrWithOneThatCantBeRead(@TempDir final Path root) throws IOException {
        final Baseline none = Baseline.find(root.toString());
        Files.createDirectories(root.resolve(Baseline.FILE));

        assertAll(
                () -> assertThat(none.contains(Kind.TCP, remote("db.example.invalid", 5432))).isFalse(),
                () -> assertThat(Baseline.find(root.toString()).contains(Kind.TCP, remote("db.example.invalid", 5432)))
                        .as("a folder, not a file").isFalse(),
                () -> assertThat(Baseline.fileFor(root.resolve("calls.jsonl")).getFileName().toString())
                        .isEqualTo("calls-baseline.json"));
    }

    // A JDBC connection that the test bench sent to a stand-in has a line of its own, which is no call to allow.
    @Test
    void neverListsAConnectionSentToAStandIn(@TempDir final Path root) throws IOException {
        final String headedFor = "jdbc:postgresql://db.example.invalid:5432/orders";
        recorded.decider("root=" + root).redirected(Target.ofDatabase(headedFor), "jdbc:h2:mem:orders");
        final String line = recorded.calls().get(0).toJson();
        assertAll(
                () -> assertThat(line).startsWith("{\"kind\":\"database\",\"target\":\"" + headedFor
                        + "\",\"outcome\":\"redirected\",\"redirected_to\":\"jdbc:h2:mem:orders\""),
                () -> assertThat(recorded.schemaProblems()).isEmpty(),
                () -> assertThat(new Baseline(Collections.<String>emptySet(), root.toString()).of(line + "\n"))
                        .doesNotContain("database"));
    }
}
