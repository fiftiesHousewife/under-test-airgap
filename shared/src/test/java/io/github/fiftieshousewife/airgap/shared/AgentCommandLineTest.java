package io.github.fiftieshousewife.airgap.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// The agent goes on the bootstrap class path as well as being named; its settings follow where it reports, the root
// and the settings file, in the order given; only a test JVM may attach agents to itself; a path with a space is quoted
// on one line.
@SuppressFBWarnings(value = "DMI_HARDCODED_ABSOLUTE_FILENAME",
        justification = "The paths are made up, to compare as text; nothing opens them")
class AgentCommandLineTest {

    private static final File JAR = new File("/repo/airgap-agent-1.0.jar");
    private static final File REPORT = new File("/work/orders/target/airgap/x/calls.jsonl");
    private static final File ROOT = new File("/work/orders");

    private static AgentCommandLine.AgentCommandLineBuilder line() {
        return AgentCommandLine.builder().jar(JAR).report(REPORT).root(ROOT);
    }

    @Test
    void startsTheJvmWithTheAgentAndItsSettings() {
        final File settings = new File("/work/orders/testing/airgap.yaml");
        assertAll(
                () -> assertThat(line().settingsFile(settings).settings(Arrays.asList("mode=log", "run=test")).build()
                        .arguments()).containsExactly("-Xbootclasspath/a:" + JAR.getAbsolutePath(),
                        "-javaagent:" + JAR.getAbsolutePath() + "=report=" + REPORT.getAbsolutePath() + ";root="
                                + ROOT.getAbsolutePath() + ";settings=" + settings.getAbsolutePath()
                                + ";mode=log;run=test", AgentCommandLine.ALLOW_ATTACH_SELF),
                () -> assertThat(line().settings(Collections.singletonList("run=application")).build().arguments())
                        .hasSize(2).last().asString().endsWith(";run=application").doesNotContain("settings="),
                () -> assertThat(line().settings(AgentCommandLine.LOCAL_START).build().arguments().get(1))
                        .endsWith(";run=local-start;mode=refuse"));
    }

    @Test
    void quotesAnArgumentWithASpaceInIt() {
        final File jar = new File("/My Tools/airgap-agent.jar");
        assertThat(line().jar(jar).build().line())
                .startsWith("\"-Xbootclasspath/a:" + jar.getAbsolutePath() + "\" \"-javaagent:");
    }

    @Test
    void refusesAPathOrASettingThatWouldAddASettingOfItsOwn() {
        assertAll(
                () -> assertThatIllegalArgumentException().isThrownBy(() -> line()
                        .root(new File("/work/x;mode=off")).build().arguments()).withMessageContaining("holds a ;"),
                () -> assertThatIllegalArgumentException().isThrownBy(() -> line()
                        .settings(Arrays.asList("allow=a.example;mode=off")).build().arguments())
                        .withMessageContaining("allow=a.example;mode=off"));
    }
}
