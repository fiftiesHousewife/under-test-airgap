package io.github.fiftieshousewife.airgap.build;

import java.io.File;
import java.util.Locale;
import org.gradle.api.Project;
import org.gradle.api.tasks.testing.Test;

/**
 * {@code -PflightRecordings=<folder>}: each test task's JVM, and every JVM it starts (TestKit's Gradle daemons, the
 * local-start loop's applications, Maven), records itself with JDK Flight Recorder, through {@code JAVA_TOOL_OPTIONS},
 * which each child JVM inherits. The recordings go to {@code <folder>/<project>-<task>/}, one a JVM, named by JFR with
 * the process id and the time, written as each JVM ends; a JVM killed outright writes none. Run the task with
 * {@code --rerun}, as the setting doesn't make a task out of date. A folder, not a {@code %p} in a file's name, which
 * JDK 17 writes as it stands, so every JVM would write over one file.
 */
final class FlightRecordings {

    private static final String TOOL_OPTIONS = "JAVA_TOOL_OPTIONS";

    private FlightRecordings() {
    }

    static void recordEachTestJvm(final Project project, final String folder) {
        project.getTasks().withType(Test.class).configureEach(test -> {
            final File into = new File(project.file(folder), project.getName() + "-" + test.getName());
            final Object inherited = test.getEnvironment().get(TOOL_OPTIONS);
            final String recording = String.format(Locale.ROOT,
                    "-XX:StartFlightRecording=filename=%s,settings=profile,dumponexit=true", into);
            test.environment(TOOL_OPTIONS, inherited == null ? recording : inherited + " " + recording);
            test.doFirst(task -> into.mkdirs());
        });
    }
}
