package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.LocalStart;
import io.github.fiftieshousewife.airgap.localstart.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.Outcome;
import io.github.fiftieshousewife.airgap.localstart.ProcessStarter;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;

/**
 * The goal {@code local-start}: makes the module's application start on its own, by the local-start loop. Each start
 * runs the module's main class on its runtime class path, with the airgap agent refusing every call to another
 * machine; the local profile is written under {@code target/airgap/local-start}. The settings are
 * {@code testing/airgap-local-start.json} at the build's root. A loop that stops for a person fails the build, saying
 * why. Its parameters are set by Maven, as {@code plugin.xml} says.
 */
@SuppressFBWarnings(value = {"UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR", "UWF_UNWRITTEN_FIELD"},
        justification = "Maven sets each parameter field from the plugin's descriptor")
public final class LocalStartMojo extends AbstractMojo {

    private MavenProject project;
    private MavenSession session;
    private List<Artifact> pluginArtifacts;
    private String mainClass;
    private String java;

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

    private void report(final Outcome outcome) throws MojoFailureException {
        outcome.getStarts().forEach(line -> getLog().info("airgap: " + line));
        outcome.getStandIns().forEach((name, standIn) -> getLog().info("airgap: stand-in " + name + "="
                + standIn.getValue() + " (" + standIn.getWhy() + ")"));
        if (!outcome.isFinished()) {
            throw new MojoFailureException("airgap: " + outcome.getMessage());
        }
        getLog().info("airgap: " + outcome.getMessage());
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The module's own folders, from Maven's model")
    private Outcome loop() throws IOException, InterruptedException, DependencyResolutionRequiredException,
            MojoExecutionException {
        final LocalStartSettings settings = LocalStartSettings.read(root());
        final File folder = new File(project.getBuild().getDirectory(), "airgap/local-start");
        final File report = new File(folder, "calls.jsonl");
        final List<String> command = MavenStartCommand.builder().java(javaProgram(java))
                .agent(Agents.jar(pluginArtifacts)).report(report).root(root())
                .classPath(project.getRuntimeClasspathElements())
                .mainClass(chooseMainClass(new File(project.getBuild().getOutputDirectory())))
                .arguments(settings.getArguments()).profileFolder(folder).build().toList();
        return LocalStart.builder().standIns(new StandIns(settings)).maxStarts(settings.getMaxStarts()).report(report)
                .profile(new File(folder, "application-local.properties"))
                .starter(ProcessStarter.builder().command(command).directory(project.getBasedir())
                        .environment(Collections.<String, String>emptyMap()).readyLog(settings.getReadyLog())
                        .timeLimitSeconds(settings.getTimeLimitSeconds()).settleSeconds(settings.getSettleSeconds())
                        .log(new File(folder, "start.log")).build()).build().run();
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
        return given == null || given.isEmpty()
                ? new File(System.getProperty("java.home"), "bin" + File.separator + "java").getAbsolutePath() : given;
    }
}
