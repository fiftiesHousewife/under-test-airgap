package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.model.Model;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The goal, run for real: each start is a JVM with the real agent, running an application compiled with these tests.
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
        justification = "The test classes' own folder, and the libraries on the tests' class path")
class LocalStartMojoTest {

    private static File agentJar() {
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (entry.contains("airgap-agent") && entry.endsWith(".jar")) {
                return new File(entry);
            }
        }
        throw new IllegalStateException("the agent's jar isn't on the tests' class path");
    }

    // The libraries the tests' applications use, Spring's web client and Jackson, as the project's dependencies
    private static Set<Artifact> libraries() {
        final Set<Artifact> libraries = new LinkedHashSet<>();
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            final String name = new File(entry).getName();
            if (entry.endsWith(".jar") && (name.startsWith("spring-") || name.startsWith("jackson-"))) {
                final DefaultArtifactHandler jar = new DefaultArtifactHandler("jar");
                jar.setAddedToClasspath(true);
                final Artifact library = new DefaultArtifact("library", name, "1.0", "compile", "jar", "", jar);
                library.setFile(new File(entry));
                libraries.add(library);
            }
        }
        return libraries;
    }

    private static LocalStartMojo goal(final Path root, final Class<?> application)
            throws IOException, URISyntaxException {
        return goal(root, application, "");
    }

    private static LocalStartMojo goal(final Path root, final Class<?> application, final String systems)
            throws IOException, URISyntaxException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve("testing/airgap-local-start.json"),
                ("{\"arguments\": [], \"settle\": 0, \"time_limit\": 30, \"max_starts\": 2" + systems + "}")
                        .getBytes(StandardCharsets.UTF_8));
        final MavenProject project = new MavenProject(new Model());
        project.setFile(root.resolve("pom.xml").toFile());
        project.setArtifacts(libraries());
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

    private static final String RATES = ", \"systems\": [{\"id\": \"rates\", \"addresses\": "
            + "[\"https://rates.example.invalid/api\"], \"approach\": \"recorded-responses\", "
            + "\"settings\": [\"rates.url\"]}]";

    @Test
    void finishesWithAStandInServerAnsweringWhatTheApplicationNeedsToStart(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final LocalStartMojo goal = goal(root, ServiceCallingApplication.class, RATES);
        Files.createDirectories(root.resolve("testing/airgap-stand-ins"));
        Files.write(root.resolve("testing/airgap-stand-ins/rates.json"),
                "{\"responses\": [{\"path\": \"/api/rates\", \"body\": {\"GBP\": 1.25}}]}"
                        .getBytes(StandardCharsets.UTF_8));

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void namesTheRequestAStandInServerHadNoAnswerForWhenTheStartFails(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final LocalStartMojo goal = goal(root, ServiceCallingApplication.class, RATES);

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("the start failed with no refused call")
                .hasMessageContaining("rates: GET /api/rates");
    }

    // Nothing recorded: the first start reads an empty object and fails; the loop builds an answer from the class the
    // application reads it into, through RestTemplate's Jackson, and the next start is ready.
    @Test
    void finishesWithAnAnswerBuiltFromTheClassTheApplicationReadsItInto(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final LocalStartMojo goal = goal(root, RatesApplication.class, RATES);

        assertAll(
                () -> assertThatCode(goal::execute).doesNotThrowAnyException(),
                () -> assertThat(new String(Files.readAllBytes(root.resolve("target/airgap/local-start/stand-ins"
                        + "/rates.json")), StandardCharsets.UTF_8)).as("built, for a person to review")
                        .contains("\"path\": \"/api/rates\"", "\"base\":\"base\"", "\"rates\":{\"key\":1.5}"));
    }
}
