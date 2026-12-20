package io.github.fiftieshousewife.airgap.build;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.quality.Pmd;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.api.tasks.testing.Test;

/**
 * How every project in this repo is checked and compiled.
 *
 * <ul>
 *   <li>{@code -Pquick}: the check to run while working, in a few minutes. It leaves out the integration tests, the
 *       examples' and the dialect contracts' tests, the test classes tagged {@code slow} (each starts a whole
 *       application or build).</li>
 *   <li>Neither runs mutation testing: it takes over an hour, so {@code mutationTests} runs on its own, in a weekly
 *       workflow and before a release.</li>
 *   <li>{@code -Psandbox}: in an AI assistant's sandbox, leaves out the test classes tagged {@code no-sandbox}, which
 *       serve on this machine's own addresses or download, and the coverage check, which those left out would fail.
 *       </li>
 *   <li>javac runs in a process of its own, so Lombok's access to javac's internals can be declared to a JDK from 23
 *       on (see {@link LombokOnNewJdks}).</li>
 *   <li>PMD's advice goes only to its report: printed, it buries the build's own output.</li>
 *   <li>A package may hold 25 classes (see {@link PackageSize}): one that reaches it is split by moving a group of 5 to
 *       10 classes out, never into packages of one or two classes.</li>
 *   <li>{@code -PflightRecordings=<folder>}: every test JVM, and each JVM it starts, records itself with JDK Flight
 *       Recorder (see {@link FlightRecordings}), to find where a slow test task spends its time.</li>
 * </ul>
 */
public final class AirgapBuildPlugin implements Plugin<Project> {

    private static final List<String> SLOW_TEST_PROJECTS = Arrays.asList("examples", "dialect-contracts");

    @Override
    public void apply(final Project project) {
        PackageSize.limit(project);
        final boolean quick = project.getProviders().gradleProperty("quick").isPresent();
        if (quick) {
            leaveOutSlowTests(project);
        }
        if (project.getProviders().gradleProperty("sandbox").isPresent()) {
            project.getTasks().withType(Test.class).configureEach(test -> test.useJUnitPlatform(platform -> platform
                    .excludeTags("no-sandbox")));
            project.getTasks().matching(task -> "jacocoTestCoverageVerification".equals(task.getName()))
                    .configureEach(task -> task.setEnabled(false));
        }
        final String recordings = project.getProviders().gradleProperty("flightRecordings").getOrNull();
        if (recordings != null) {
            FlightRecordings.recordEachTestJvm(project, recordings);
        }
        project.getTasks().withType(JavaCompile.class).configureEach(compile -> {
            compile.getOptions().setFork(true);
            compile.getOptions().getForkOptions().getJvmArgumentProviders().add(new LombokOnNewJdks(
                    compile.getJavaCompiler().map(javac -> javac.getMetadata().getLanguageVersion().asInt())));
        });
        project.getTasks().withType(Pmd.class).matching(pmd -> "pmdAdvice".equals(pmd.getName()))
                .configureEach(pmd -> pmd.setConsoleOutput(false));
    }

    private static void leaveOutSlowTests(final Project project) {
        final List<String> slow = SLOW_TEST_PROJECTS.contains(project.getName())
                ? Collections.singletonList("test") : Collections.emptyList();
        project.getTasks().matching(task -> "integrationTest".equals(task.getName()) || slow.contains(task.getName()))
                .configureEach(task -> task.setEnabled(false));
        project.getTasks().withType(Test.class).configureEach(test -> test.useJUnitPlatform(platform -> platform
                .excludeTags("slow")));
    }
}
