package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The generator runs as the start does, under the same agent with a report of its own, on the application's class
// path and the loop's own code; a start that names no class path gets no generator.
class GeneratorCommandTest {

    @Test
    void runsTheGeneratorAsTheStartRunsTheApplication(@TempDir final Path folder) {
        final List<String> start = Arrays.asList("/jdk/bin/java", "-Xbootclasspath/a:agent.jar",
                "-javaagent:agent.jar=report=/b/calls.jsonl;root=/r;run=local-start;mode=refuse", "-cp", "app.jar",
                "com.example.Main", "--spring.profiles.active=local");
        final List<String> command = GeneratorCommand.of(start, folder.toFile());
        assertAll(
                () -> assertThat(command.subList(0, 2)).containsExactly("/jdk/bin/java", "-Xbootclasspath/a:agent.jar"),
                () -> assertThat(command.get(2)).isEqualTo("-javaagent:agent.jar=report="
                        + folder.resolve("answers-calls.jsonl") + ";root=/r;run=local-start;mode=refuse"),
                () -> assertThat(command.get(4)).startsWith("app.jar" + File.pathSeparator),
                () -> assertThat(command.get(5)).isEqualTo(GeneratorCommand.GENERATOR),
                () -> assertThat(command).hasSize(6),
                () -> assertThat(GeneratorCommand.of(Arrays.asList("java", "-jar", "app.jar"), folder.toFile()))
                        .isEmpty());
    }
}
