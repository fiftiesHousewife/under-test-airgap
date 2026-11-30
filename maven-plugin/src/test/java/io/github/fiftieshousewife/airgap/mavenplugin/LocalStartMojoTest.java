package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.model.Model;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The goal, run for real: each start is a JVM with the real agent, running an application compiled with these tests.
class LocalStartMojoTest {

    private static File agentJar() {
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (entry.contains("airgap-agent") && entry.endsWith(".jar")) {
                return new File(entry);
            }
        }
        throw new IllegalStateException("the agent's jar isn't on the tests' class path");
    }

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The test classes' own folder")
    private static LocalStartMojo goal(final Path root, final Class<?> application)
            throws IOException, URISyntaxException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve("testing/airgap-local-start.json"),
                "{\"arguments\": [], \"settle\": 0, \"time_limit\": 30, \"max_starts\": 2}"
                        .getBytes(StandardCharsets.UTF_8));
        final MavenProject project = new MavenProject(new Model());
        project.setFile(root.resolve("pom.xml").toFile());
        project.getBuild().setDirectory(root.resolve("target").toString());
        project.getBuild().setOutputDirectory(Paths.get(application.getProtectionDomain().getCodeSource()
                .getLocation().toURI()).toString());
        final Artifact agent = new DefaultArtifact("io.github.fiftieshousewife.airgap", "airgap-agent", "1.0",
                "runtime", "jar", "", new DefaultArtifactHandler("jar"));
        agent.setFile(agentJar());
        return new LocalStartMojo().with(project, Collections.singletonList(agent), application.getName());
    }

    @Test
    void finishesForAnApplicationThatStartsReachingNothing(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final LocalStartMojo goal = goal(root, ReadyApplication.class);

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void failsTheBuildNamingTheCallForAnApplicationThatReachesASystemNobodyStandsInFor(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final LocalStartMojo goal = goal(root, UnreachableApplication.class);

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("host-lookup billing.example.invalid")
                .hasMessageContaining("no system in the list has this address");
    }
}
