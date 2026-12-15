package io.github.fiftieshousewife.airgap.maven;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.ShippedSkills;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;
import javax.inject.Named;
import javax.inject.Singleton;
import org.apache.maven.AbstractMavenLifecycleParticipant;
import org.apache.maven.MavenExecutionException;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.MavenProject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The extension Maven calls: once it has read every module's pom, it adds the agent to each module's test and
 * application runs, in memory, and when the build ends it names each report that has calls in it, and the calls
 * the build's baseline doesn't list ({@link BaselineReports}), adding them to it with
 * {@code -Dairgap.baseline=update}. Maven finds it through {@code META-INF/sisu/javax.inject.Named}.
 */
@Named("airgap")
@Singleton
public final class AirgapLifecycle extends AbstractMavenLifecycleParticipant {

    private static final Logger LOG = LoggerFactory.getLogger(AirgapLifecycle.class);

    @Override
    public void afterProjectsRead(final MavenSession session) throws MavenExecutionException {
        final Guarding guarding;
        try {
            final ClassLoader loader = AirgapLifecycle.class.getClassLoader();
            guarding = Guarding.builder()
                    .agent(Jars.find(loader, Jars.AGENT_CLASS, "airgap-agent"))
                    .listener(Jars.find(loader, Jars.LISTENER_CLASS, "airgap-junit"))
                    .root(root(session))
                    .userProperties(userProperties(session))
                    .build();
        } catch (IllegalStateException missing) {
            throw new MavenExecutionException(missing.getMessage(), missing);
        }
        for (final MavenProject project : session.getProjects()) {
            TestPlugins.guard(project, guarding);
            RunPlugins.guard(project, guarding, session.getGoals());
        }
        writeSkills(root(session));
    }

    // The AI assistant skills airgap ships, written into the build's root where missing or out of date
    @SuppressFBWarnings(value = "CRLF_INJECTION_LOGS", justification = "Logged through Maven's own logger")
    static void writeSkills(final File root) throws MavenExecutionException {
        try {
            ShippedSkills.written(root, new File(root, "target/airgap/skills")).forEach(row -> LOG.info("airgap: {}",
                    row));
        } catch (IOException e) {
            throw new MavenExecutionException("airgap: can't write the skills airgap ships into " + root, e);
        }
    }

    @Override
    @SuppressFBWarnings(value = "CRLF_INJECTION_LOGS",
            justification = "Logged through Maven's own logger; the names are from the build's own poms")
    public void afterSessionEnd(final MavenSession session) {
        final List<File> runs = new ArrayList<>();
        final long started = session.getRequest().getStartTime().getTime();
        for (final MavenProject project : session.getProjects()) {
            RunLines.of(project.getBuild().getDirectory(), started).forEach(LOG::info);
            for (final File report : reports(project)) {
                LOG.info("airgap: {} made risky calls; see {}", project.getArtifactId(), report);
                runs.add(report.getParentFile());
            }
        }
        final boolean update = "update".equals(userProperties(session).getProperty("airgap.baseline"));
        try {
            BaselineReports.of(runs, new File(root(session), BaselineFile.COMMITTED), update).forEach(LOG::info);
        } catch (IOException unreadable) {
            LOG.warn("airgap: couldn't read or update the baseline: {}", unreadable.toString());
        }
    }

    // Each of a module's runs' reports, where a run made calls.
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The folders come from Maven's own model of the build, only read")
    private static List<File> reports(final MavenProject project) {
        return Arrays.stream(ReportFiles.runsIn(new File(project.getBuild().getDirectory(), ReportFiles.FOLDER)))
                .map(run -> new File(run, ReportFiles.REPORT)).filter(File::isFile).collect(Collectors.toList());
    }

    // The build's root folder: the top-level project's, or else the folder Maven was started in.
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The paths come from Maven's own model of the build being run, only read")
    private static File root(final MavenSession session) {
        final MavenProject top = session.getTopLevelProject();
        return top != null && top.getBasedir() != null ? top.getBasedir()
                : new File(session.getExecutionRootDirectory());
    }

    private static Properties userProperties(final MavenSession session) {
        final Properties given = session.getUserProperties();
        return given == null ? new Properties() : given;
    }
}
