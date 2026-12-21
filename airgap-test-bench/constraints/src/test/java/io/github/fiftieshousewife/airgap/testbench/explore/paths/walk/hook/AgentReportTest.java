package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentReportTest {

    private static final MethodRef HANDLER = new MethodRef("app/Loans", "create", "(Ljava/lang/String;)V");
    private static final MethodRef CHECK = new MethodRef("app/Check", "run", "()V");

    @Test
    @DisplayName("A method is read as the agent writes it: its class's binary name, its name and its descriptor")
    void readsAMethodAsTheAgentWritesIt() {
        assertAll(
                () -> assertThat(AgentReport.written(HANDLER)).isEqualTo("app.Loans.create(Ljava/lang/String;)V"),
                () -> assertThat(AgentReport.parsed(AgentReport.written(HANDLER))).isEqualTo(HANDLER));
    }

    @Test
    @DisplayName("The methods entered with a handler come from every request recorded entering it, none from others")
    void readsTheMethodsEnteredWithTheHandler(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-entered.jsonl"), Arrays.asList(
                "{\"id\":\"1\",\"methods\":[\"app.Loans.create(Ljava/lang/String;)V\",\"app.Check.run()V\"]}",
                "{\"id\":\"2\",\"methods\":[\"app.Other.run()V\"]}"), StandardCharsets.UTF_8);
        assertThat(new AgentReport(folder.resolve("calls.jsonl")).enteredWith(HANDLER))
                .containsExactlyInAnyOrder(HANDLER, CHECK);
    }
}
