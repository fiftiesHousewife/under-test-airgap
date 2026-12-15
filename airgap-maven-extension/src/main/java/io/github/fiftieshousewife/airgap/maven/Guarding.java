package io.github.fiftieshousewife.airgap.maven;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.AgentCommandLine;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.SettingsFiles;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import org.apache.maven.project.MavenProject;

// What every guarded run in one build shares: the jars, the build's root folder, and the command line's settings
// (userProperties: the -D settings given to Maven).
@Getter
@Builder
final class Guarding {

    @NonNull
    private final File agent;
    @NonNull
    private final File listener;
    @NonNull
    private final File root;
    @NonNull
    private final Properties userProperties;

    // Where one run of a module reports, with the module's settings file, or the nearest above it up to the root.
    //
    // project: the module
    // name: the run's name, as its report folder: surefire-default-test, say
    // run: test or application
    // Returns the run
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The paths come from Maven's own model of the build being run, only read")
    GuardedRun run(final MavenProject project, final String name, final String run) {
        final File settings = SettingsFiles.nearest(project.getBasedir(), root);
        return GuardedRun.builder()
                .report(ReportFiles.reportOf(new File(project.getBuild().getDirectory()), name))
                .root(root)
                .settings(settings)
                .mode(userProperties.getProperty("airgap.mode"))
                .run(run)
                .build();
    }

    // Returns the arguments that start a run with the agent, each on its own
    List<String> arguments(final GuardedRun run) {
        return commandLine(run).arguments();
    }

    // Returns the arguments that start a run with the agent, as one line
    String line(final GuardedRun run) {
        return commandLine(run).line();
    }

    // The run's mode, if Maven's command line gives one, then its kind, after where it reports and its settings file
    private AgentCommandLine commandLine(final GuardedRun run) {
        final List<String> settings = new ArrayList<>();
        if (run.getMode() != null) {
            settings.add("mode=" + run.getMode());
        }
        settings.add("run=" + run.getRun());
        return AgentCommandLine.builder().jar(agent).report(run.getReport()).root(run.getRoot())
                .settingsFile(run.getSettings()).settings(settings).build();
    }
}
