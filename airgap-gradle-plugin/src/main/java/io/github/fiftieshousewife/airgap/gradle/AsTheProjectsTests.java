package io.github.fiftieshousewife.airgap.gradle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.FileCollection;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.testing.Test;

// The tests airgap writes read the application's classes and resources as the project's own tests do, so they wait
// for what the project's test task waits for: a build often has a task write into build/resources/main, and makes its
// test task depend on it by hand; without the same, Gradle refuses to compile or run airgap's tests. Read when the
// tasks run, after the build has said what its test task needs.
final class AsTheProjectsTests {

    private AsTheProjectsTests() {
    }

    static void dependOnWhatTheTestsNeed(final Project project, final SourceSet tests) {
        final Callable<Object> needs = () -> {
            final Task test = project.getTasks().findByName(JavaPlugin.TEST_TASK_NAME);
            return test == null ? Collections.emptySet() : test.getDependsOn();
        };
        project.getTasks().named(tests.getCompileJavaTaskName()).configure(compile -> compile.dependsOn(needs));
        project.getTasks().named(CharacterizationTests.TEST_TASK).configure(test -> test.dependsOn(needs));
    }

    // The tests start the application as the loop did, so they run on the class path of the start task the loop ran
    // it with, after their own: whatever the build adds there, such as a server a war leaves to its container in
    // providedRuntime, is there for the tests too. None when there is no such task.
    static void runAsTheApplicationStarts(final Project project, final Test test) {
        test.setClasspath(test.getClasspath().plus(startedOn(project)));
        LocalStartTask.notCached(test, "its class path holds the start task's, read as it runs");
    }

    static FileCollection startedOn(final Project project) {
        return project.files((Callable<Object>) () -> {
            final Task start = project.getTasks().findByName(LocalStartTask.settings(project).getTask());
            return start instanceof JavaExec ? ((JavaExec) start).getClasspath() : Collections.emptySet();
        });
    }

    // The tests start the whole application in their JVM, as a project's own tests often do, so characterizationTest
    // takes the heap and the JVM arguments the project's test task has, such as a larger heap or metaspace, where the
    // build gives characterizationTest none of its own: Gradle's default heap for a test JVM is too small for many
    // applications. Read as the task starts, after the build has set its test task up
    static void withTheTestsMemory(final Project project, final Test test) {
        test.doFirst(new TheTestsMemory(project));
    }

    // The agent's own argument is left out
    static void copyMemory(final Test from, final Test to) {
        if (to.getMaxHeapSize() == null) {
            to.setMaxHeapSize(from.getMaxHeapSize());
        }
        if (to.getMinHeapSize() == null) {
            to.setMinHeapSize(from.getMinHeapSize());
        }
        final List<String> arguments = new ArrayList<>(to.getJvmArgs());
        from.getJvmArgs().stream().filter(arg -> !arguments.contains(arg) && !arg.startsWith("-javaagent:"))
                .forEach(arguments::add);
        to.setJvmArgs(arguments);
    }

    private static final class TheTestsMemory implements Action<Task> {

        private final Project project;

        TheTestsMemory(final Project project) {
            this.project = project;
        }

        @Override
        public void execute(final Task task) {
            final Task own = project.getTasks().findByName(JavaPlugin.TEST_TASK_NAME);
            if (own instanceof Test && task instanceof Test) {
                copyMemory((Test) own, (Test) task);
            }
        }
    }
}
