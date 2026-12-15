package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.model.Model;
import org.apache.maven.project.MavenProject;

// The goal, set up to run for real: each start is a JVM with the real agent, running an application compiled with
// these tests, with the libraries on the tests' class path as the project's. The loop prints plain lines, as in CI,
// so its failure message holds what each start found.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
        justification = "The test classes' own folder, and the libraries on the tests' class path")
final class TestBenchRuns {

    static final String RATES = ", \"systems\": [{\"id\": \"rates\", \"addresses\": "
            + "[\"https://rates.example.invalid/api\"], \"approach\": \"recorded-responses\", "
            + "\"settings\": [\"rates.url\"]}]";
    private static final List<String> LIBRARIES = Arrays.asList("spring-", "jackson-", "gson-", "feign-", "reactor-",
            "reactive-streams-", "micrometer-");
    private static final Pattern AGENT_JAR = Pattern.compile("airgap-agent-\\d.*\\.jar");

    private TestBenchRuns() {
    }

    private static File agentJar() {
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (AGENT_JAR.matcher(new File(entry).getName()).matches()) {
                return new File(entry);
            }
        }
        throw new IllegalStateException("the agent's jar isn't on the tests' class path");
    }

    // The libraries the tests' applications use, the HTTP clients and JSON libraries, as the project's dependencies
    private static Set<Artifact> projectLibraries() {
        final Set<Artifact> libraries = new LinkedHashSet<>();
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            final String name = new File(entry).getName();
            if (entry.endsWith(".jar") && LIBRARIES.stream().anyMatch(name::startsWith)) {
                final DefaultArtifactHandler jar = new DefaultArtifactHandler("jar");
                jar.setAddedToClasspath(true);
                final Artifact library = new DefaultArtifact("library", name, "1.0", "compile", "jar", "", jar);
                library.setFile(new File(entry));
                libraries.add(library);
            }
        }
        return libraries;
    }

    static TestBenchMojo goal(final Path root, final Class<?> application)
            throws IOException, URISyntaxException {
        return goal(root, application, "");
    }

    static TestBenchMojo goal(final Path root, final Class<?> application, final String systems)
            throws IOException, URISyntaxException {
        Files.createDirectories(root.resolve("testing"));
        Files.write(root.resolve("testing/airgap-test-bench.json"),
                ("{\"arguments\": [], \"settle\": 0, \"time_limit\": 30, \"max_starts\": 2, \"console\": \"lines\""
                        + systems + "}")
                        .getBytes(StandardCharsets.UTF_8));
        final MavenProject project = new MavenProject(new Model());
        project.setFile(root.resolve("pom.xml").toFile());
        project.setArtifacts(projectLibraries());
        project.getBuild().setDirectory(root.resolve("target").toString());
        project.getBuild().setOutputDirectory(Paths.get(application.getProtectionDomain().getCodeSource()
                .getLocation().toURI()).toString());
        final Artifact agent = new DefaultArtifact("io.github.fiftieshousewife.airgap", "airgap-agent", "1.0",
                "runtime", "jar", "", new DefaultArtifactHandler("jar"));
        agent.setFile(agentJar());
        return new TestBenchMojo().with(project, Collections.singletonList(agent), application.getName());
    }
}
