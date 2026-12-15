package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.fortesting.ForTesting;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;
import java.util.concurrent.Callable;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.dsl.DependencyHandler;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.testing.Test;
import org.gradle.api.tasks.testing.logging.TestExceptionFormat;

// Sets up the component written for testing as a source set of its own, characterizationTests, run by
// characterizationTest: the files local start generates in build/generated/airgap/characterization-tests until they are
// adopted, and src/characterization-tests from then on. It compiles against the application's classes and their
// dependencies, never the project's test dependencies, so its own JUnit, RestAssured, airgap's stand-ins and H2 can't
// clash with a JUnit the project's tests use. characterizationTest runs it with the agent, which stands in through the
// redirects copied beside its report. airgapAdoptCharacterizationTests copies the generated files into
// src/characterization-tests.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The project's own folders")
final class CharacterizationTests {

    static final String SOURCE_SET = "characterizationTests";
    static final String TEST_TASK = "characterizationTest";
    static final String ADOPT_TASK = "airgapAdoptCharacterizationTests";
    static final String GENERATED = ForTesting.GENERATED;
    static final String ADOPTED = ForTesting.ADOPTED;
    static final String DEPENDENCIES = ForTesting.DEPENDENCIES;
    private static final String DEPENDENCIES_FILE = "/io/github/fiftieshousewife/airgap/localstart/fortesting/"
            + "airgap-test-dependencies.properties";

    private CharacterizationTests() {
    }

    // A Java project's tests get the JUnit listener, and its component written for testing a source set of its own
    static void withJava(final Project project, final String group, final String version) {
        project.getDependencies().add(JavaPlugin.TEST_IMPLEMENTATION_CONFIGURATION_NAME,
                group + ":airgap-junit:" + version);
        register(project);
    }

    static void register(final Project project) {
        final SourceSetContainer sourceSets = (SourceSetContainer) project.property("sourceSets");
        final SourceSet main = sourceSets.getByName(SourceSet.MAIN_SOURCE_SET_NAME);
        final SourceSet tests = sourceSets.create(SOURCE_SET, set -> {
            set.getJava().srcDir((Callable<File>) () -> folder(project, "java"));
            set.getResources().srcDir((Callable<File>) () -> folder(project, "resources"));
        });
        extend(project, tests.getImplementationConfigurationName(), main.getImplementationConfigurationName());
        extend(project, tests.getRuntimeOnlyConfigurationName(), main.getRuntimeOnlyConfigurationName());
        addDependencies(project.getDependencies(), tests, project.files(main.getOutput()));
        registerTasks(project, tests);
        ListedDependencies.add(project, main, tests);
        AsTheProjectsTests.dependOnWhatTheTestsNeed(project, tests);
    }

    private static void extend(final Project project, final String configuration, final String from) {
        project.getConfigurations().getByName(configuration).extendsFrom(project.getConfigurations().getByName(from));
    }

    // A failed behaviour's message says which request it was and what it got back, so the tests show it whole
    private static void registerTasks(final Project project, final SourceSet tests) {
        project.getTasks().register(TEST_TASK, Test.class, test -> {
            test.setGroup("verification");
            test.setDescription("Runs the component written for testing's tests, standing in for each system.");
            test.setTestClassesDirs(tests.getOutput().getClassesDirs());
            test.setClasspath(tests.getRuntimeClasspath());
            AsTheProjectsTests.runAsTheApplicationStarts(project, test);
            test.useJUnitPlatform();
            test.getTestLogging().setExceptionFormat(TestExceptionFormat.FULL);
            NoTestsYet.allowed(test);
            test.onlyIf(ignored -> !loopFailed(project));
            test.doFirst(new CopyRedirects(project.getProjectDir(), tests.getOutput().getResourcesDir()));
            AsTheProjectsTests.withTheTestsMemory(project, test);
        });
        registerAdopting(project);
    }

    private static void registerAdopting(final Project project) {
        project.getTasks().register(ADOPT_TASK, adopt -> {
            adopt.setGroup("verification");
            adopt.setDescription("Adopts the component written for testing into " + ADOPTED + ", to commit.");
            adopt.doLast(new AdoptTests(new File(project.getProjectDir(), GENERATED),
                    new File(project.getProjectDir(), ADOPTED)));
        });
    }

    // What the settings allow, and for characterizationTest the loop's settings file too, which its tests read for the
    // values the explorer was given, such as a login's password, kept out of the tests' sources
    static ListProperty<String> allowed(final Project project, final Task task, final ListProperty<String> allow) {
        final ListProperty<String> allowed = project.getObjects().listProperty(String.class);
        allowed.addAll(allow);
        if (TEST_TASK.equals(task.getName())) {
            allowed.add("file:" + new File(LocalStartSettings.FILE).getName());
        }
        return allowed;
    }

    // The adopted folder of this kind, once the tests are adopted, else the generated one
    static File folder(final Project project, final String kind) {
        final File adopted = new File(project.getProjectDir(), ADOPTED);
        return new File(adopted.isDirectory() ? adopted : new File(project.getProjectDir(), GENERATED), kind);
    }

    private static void addDependencies(final DependencyHandler dependencies, final SourceSet tests,
            final Object classes) {
        final Properties versions = versions();
        final String implementation = tests.getImplementationConfigurationName();
        dependencies.add(implementation, classes);
        dependencies.add(implementation, dependencies.platform(versions.getProperty("junit-bom")));
        dependencies.add(implementation, versions.getProperty("junit-jupiter"));
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("junit-launcher"));
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("airgap-h2"));
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("mail-stand-in"));
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("h2"));
    }

    static Properties versions() {
        final Properties read = new Properties();
        try (InputStream in = CharacterizationTests.class.getResourceAsStream(DEPENDENCIES_FILE)) {
            read.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't read the component's test dependencies", e);
        }
        return read;
    }

    // Whether the loop ran in this build and failed: the tests that follow it would be the last start's, and read as
    // this one's
    private static boolean loopFailed(final Project project) {
        final Task loop = project.getTasks().findByName(LocalStartTask.NAME);
        return loop != null && loop.getState().getFailure() != null;
    }
}
