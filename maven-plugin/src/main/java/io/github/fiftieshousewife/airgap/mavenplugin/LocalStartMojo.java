package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.LoopFailure;
import io.github.fiftieshousewife.airgap.localstart.LoopRun;
import io.github.fiftieshousewife.airgap.localstart.Outcome;
import io.github.fiftieshousewife.airgap.localstart.console.KeptLines;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.console.Steps;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.WhenReady;
import io.github.fiftieshousewife.airgap.shared.ModuleOpenings;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import io.github.fiftieshousewife.airgap.shared.RunningJava;
import io.github.fiftieshousewife.airgap.shared.ShippedSkills;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;

/**
 * The goal {@code local-start}: makes the module's application start on its own, by the local-start loop. Each start
 * runs the module's main class on its runtime class path, with the airgap agent refusing every call to another
 * machine; the local profile is written under {@code target/airgap/local-start}. The settings are
 * {@code testing/airgap-local-start.json} at the build's root. A loop that stops for a person fails the build, saying
 * why. With {@code -Dairgap.keepRunning=true}, the ready application is kept running for requests until
 * {@code target/airgap/local-start/running.json} is deleted; with {@code -Dairgap.createsOnly=true}, the explorer
 * runs only the API document's creates first. Its parameters are set by Maven, as {@code plugin.xml} says.
 */
@SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD",
        justification = "Maven sets each parameter field from the plugin's descriptor")
public final class LocalStartMojo extends AbstractMojo {

    private MavenProject project;
    private MavenSession session;
    private List<Artifact> pluginArtifacts;
    private String mainClass;
    private String java;
    private RepositorySystem repositorySystem;
    private boolean drawn;
    private boolean keepRunning;
    private boolean createsOnly;

    // The parameters Maven sets, given directly, as the goal's tests do.
    LocalStartMojo with(final MavenProject module, final List<Artifact> artifacts, final String main) {
        this.project = module;
        this.pluginArtifacts = artifacts;
        this.mainClass = main;
        return this;
    }

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        report(outcome());
    }

    private Outcome outcome() throws MojoExecutionException {
        try {
            return loop();
        } catch (IOException | DependencyResolutionRequiredException failed) {
            throw new MojoExecutionException("airgap: the local-start loop couldn't run: " + failed.getMessage(),
                    failed);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new MojoExecutionException("airgap: the local-start loop was stopped", stopped);
        }
    }

    // The loop's lines and how it ended, unless the console drew them as the loop went, ending in its box; a stop
    // fails the build either way, so a build or CI sees it
    private void report(final Outcome outcome) throws MojoFailureException {
        if (!drawn) {
            outcome.lines().forEach(line -> getLog().info("airgap: " + line));
        }
        if (!outcome.isFinished()) {
            throw new MojoFailureException("airgap: " + outcome.getMessage());
        }
        if (!drawn) {
            getLog().info("airgap: " + outcome.getMessage());
        }
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The module's own folders, from Maven's model")
    private Outcome loop() throws IOException, InterruptedException, DependencyResolutionRequiredException,
            MojoExecutionException {
        final File root = root();
        ShippedSkills.written(root, new File(root, "target/airgap/skills")).forEach(row -> getLog().info("airgap: "
                + row));
        final LocalStartSettings settings = LocalStartSettings.read(root);
        drawn = settings.isShownAsItGoes();
        final File report = ReportFiles.reportOf(new File(project.getBuild().getDirectory()), ReportFiles.LOCAL_START);
        final File folder = report.getParentFile();
        final List<String> command = MavenStartCommand.builder().java(javaProgram(java))
                .agent(Agents.jar(pluginArtifacts)).report(report).root(root)
                .classPath(project.getRuntimeClasspathElements())
                .mainClass(chooseMainClass(new File(project.getBuild().getOutputDirectory())))
                .arguments(settings.getArguments()).profileFolder(folder).build().toList();
        final Progress progress = drawn ? new Steps(new KeptLines(folder, line -> getLog().info(line))) : Progress.NONE;
        return LoopFailure.kept(folder, () -> LoopRun.builder().settings(settings).root(root).folder(folder)
                .command(ModuleOpenings.added(command, openings(root)))
                .directory(project.getBasedir()).environment(Collections.<String, String>emptyMap()).report(report)
                .libraries(libraries()).progress(progress)
                .whenReady(WhenReady.of(keepRunning, createsOnly)).build().run());
    }

    // The options opening the JDK's modules that the build gives Maven's own JVM, in .mvn/jvm.config, which the
    // application may need as much (see ModuleOpenings)
    private static List<String> openings(final File root) throws IOException {
        final File config = new File(root, ".mvn/jvm.config");
        return ModuleOpenings.declared(config.isFile()
                ? new String(Files.readAllBytes(config.toPath()), StandardCharsets.UTF_8) : "");
    }

    // Maven's resolver, through the project's repositories; none where Maven gave the goal none, as in its tests.
    private ServerLibraries libraries() {
        return repositorySystem == null || session == null ? ServerLibraries.none()
                : new MavenLibraries(repositorySystem, session.getRepositorySession(),
                        project.getRemoteProjectRepositories());
    }

    // The build's root: the top-level project's folder, or else this module's.
    private File root() {
        final MavenProject top = session == null ? null : session.getTopLevelProject();
        return top != null && top.getBasedir() != null ? top.getBasedir() : project.getBasedir();
    }

    private String chooseMainClass(final File classes) throws IOException, MojoExecutionException {
        final String found = mainClass == null || mainClass.isEmpty() ? MainClasses.find(classes) : mainClass;
        if (found == null) {
            throw new MojoExecutionException("airgap: can't tell the application's main class: name it with"
                    + " -Dairgap.mainClass=...");
        }
        return found;
    }

    private static String javaProgram(final String given) {
        return given == null || given.isEmpty() ? RunningJava.program() : given;
    }
}
