package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The goal's parts: the command each start runs, the main class found among the module's classes, and the agent
// found among the plugin's own jars.
class MavenPluginPartsTest {

    private static void classFile(final Path classes, final String name, final String text) throws IOException {
        final Path file = classes.resolve(name.replace('.', '/') + ".class");
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        Files.write(file, text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static Artifact artifact(final String id, final File file) {
        final Artifact artifact = new DefaultArtifact("io.github.fiftieshousewife.airgap", id, "1.0", "runtime",
                "jar", "", new DefaultArtifactHandler("jar"));
        artifact.setFile(file);
        return artifact;
    }

    @Test
    void runsTheMainClassWithTheAgentRefusingThenTheLoopsArguments() {
        final List<String> command = MavenStartCommand.builder().java("java").agent(new File("agent.jar"))
                .report(new File("target", "calls.jsonl")).root(new File(".")).classPath(Arrays.asList("a", "b"))
                .mainClass("example.Orders").arguments(Collections.singletonList("--spring.profiles.active=local"))
                .profileFolder(new File("target", "local")).build().toList();

        assertAll(
                () -> assertThat(command.get(2)).startsWith("-javaagent:" + new File("agent.jar").getAbsolutePath())
                        .endsWith(";run=local-start;mode=refuse"),
                () -> assertThat(command.subList(3, 7)).containsExactly("-cp", "a" + File.pathSeparator + "b",
                        "example.Orders", "--spring.profiles.active=local"),
                () -> assertThat(command.get(7)).startsWith("--spring.config.additional-location=file:"));
    }

    @Test
    void findsTheSpringBootApplicationOrTheOnlyMainClass(@TempDir final Path folder) throws IOException {
        final Path spring = folder.resolve("spring");
        classFile(spring, "example.Orders", "main ([Ljava/lang/String;)V "
                + "Lorg/springframework/boot/autoconfigure/SpringBootApplication;");
        classFile(spring, "example.Tool", "main ([Ljava/lang/String;)V");
        final Path plain = folder.resolve("plain");
        classFile(plain, "example.Batch", "main ([Ljava/lang/String;)V");
        classFile(plain, "example.Batch$Inner", "main ([Ljava/lang/String;)V");
        final Path two = folder.resolve("two");
        classFile(two, "a.One", "main ([Ljava/lang/String;)V");
        classFile(two, "a.Two", "main ([Ljava/lang/String;)V");

        assertAll(
                () -> assertThat(MainClasses.find(spring.toFile())).isEqualTo("example.Orders"),
                () -> assertThat(MainClasses.find(plain.toFile())).isEqualTo("example.Batch"),
                () -> assertThat(MainClasses.find(two.toFile())).as("can't tell").isNull(),
                () -> assertThat(MainClasses.find(folder.resolve("none").toFile())).isNull());
    }

    @Test
    void findsTheAgentAmongThePluginsJars() {
        final File agent = new File("airgap-agent-1.0.jar");

        assertAll(
                () -> assertThat(Agents.jar(Arrays.asList(artifact("airgap-junit", new File("j.jar")),
                        artifact("airgap-agent", agent)))).isEqualTo(agent),
                () -> assertThatThrownBy(() -> Agents.jar(Collections.<Artifact>emptyList()))
                        .isInstanceOf(MojoExecutionException.class));
    }
}
