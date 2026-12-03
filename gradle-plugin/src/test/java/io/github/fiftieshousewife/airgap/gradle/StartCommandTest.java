package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// The loop runs the start task's own command, with the agent made to refuse, then its arguments and its profile's
// folder; a start task without the agent can't be used.
class StartCommandTest {

    @Test
    void makesTheAgentRefuseAndAddsTheLoopsArguments() {
        final List<String> command = StartCommand.of(Arrays.asList("java",
                "-javaagent:airgap-agent-0.5.0.jar=report=r;mode=report;run=application", "-cp", "c", "Main"),
                Collections.singletonList("--spring.profiles.active=local"), new File("build", "local"));

        assertAll(
                () -> assertThat(command.get(1)).isEqualTo("-javaagent:airgap-agent-0.5.0.jar=report="
                        + new File(new File("build", "local"), "calls.jsonl").getAbsolutePath()
                        + ";run=local-start;mode=refuse"),
                () -> assertThat(command.subList(5, 7)).containsExactly("--spring.profiles.active=local",
                        "--spring.config.additional-location=file:" + new File("build", "local").getAbsolutePath()
                                + File.separator),
                () -> assertThatThrownBy(() -> StartCommand.of(Arrays.asList("java", "Main"),
                        Collections.<String>emptyList(), new File("build"))).hasMessageContaining("doesn't run with"));
    }
}
