package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// The check runs on the start's java, with the agent's jar and H2 on its class path; with no agent, or no H2, there is
// no check. What it says is read a statement a line, under H2's version.
class CheckCommandTest {

    @Test
    void runsTheStartsJavaWithTheAgentsJarAndH2() {
        final List<String> start = Arrays.asList("jdk/bin/java", "-Xbootclasspath/a:lib/airgap-agent-1.0.jar",
                "-javaagent:lib/airgap-agent-1.0.jar=report=/b/calls.jsonl;run=local-start", "-jar", "app.jar");
        final List<File> h2 = Collections.singletonList(new File("repo/h2-2.5.252.jar"));
        final Checked checked = new Checked(new File("s.sql"), Arrays.asList("2.5.252", "a\t0\t", "b\t42122\tmissing"));
        assertAll(
                () -> assertThat(CheckCommand.of(start, h2)).containsExactly("jdk/bin/java", "-cp",
                        "lib/airgap-agent-1.0.jar" + File.pathSeparator + new File("repo/h2-2.5.252.jar")
                                .getAbsolutePath(), CheckCommand.CHECK),
                () -> assertThat(CheckCommand.of(start.subList(0, 2), h2)).isEmpty(),
                () -> assertThat(CheckCommand.of(start, Collections.<File>emptyList())).isEmpty(),
                () -> assertThat(checked.getH2()).isEqualTo("2.5.252"),
                () -> assertThat(checked.getRejected()).containsExactly("b"),
                () -> assertThat(checked.messageOf("b")).isEqualTo("missing"),
                () -> assertThat(checked.codeOf("none")).isZero());
    }
}
