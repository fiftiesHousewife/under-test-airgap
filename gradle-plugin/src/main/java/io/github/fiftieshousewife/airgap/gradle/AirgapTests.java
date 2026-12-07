package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.fortesting.ForTesting;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import java.util.concurrent.Callable;
import org.gradle.api.Project;
import org.gradle.api.artifacts.dsl.DependencyHandler;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.testing.Test;

// Sets up the component written for testing as a source set of its own, airgapTests, run by airgapTest: the files local
// start generates in build/generated/airgap/tests until they are adopted, and src/airgap-tests from then on.
// It compiles against the application's classes and their dependencies, never the project's test dependencies, so
// its own JUnit, RestAssured, airgap's stand-ins and H2 can't clash with a JUnit the project's tests use. airgapTest
// runs it with the agent, which stands in through the redirects copied beside its report.
// airgapAdoptTests copies the generated files into src/airgap-tests.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The project's own folders")
final class AirgapTests {

    static final String SOURCE_SET = "airgapTests";
    static final String TEST_TASK = "airgapTest";
    static final String ADOPT_TASK = "airgapAdoptTests";
    static final String GENERATED = ForTesting.GENERATED;
    static final String ADOPTED = ForTesting.ADOPTED;
    static final String DEPENDENCIES = ForTesting.DEPENDENCIES;
    private static final String REST_ASSURED = "io.rest-assured:rest-assured:";
    private static final String DEPENDENCIES_FILE = "/io/github/fiftieshousewife/airgap/localstart/fortesting/"
            + "airgap-test-dependencies.properties";

    private AirgapTests() {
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
        addListed(project, main, tests);
        registerTasks(project, tests);
    }

    private static void extend(final Project project, final String configuration, final String from) {
        project.getConfigurations().getByName(configuration).extendsFrom(project.getConfigurations().getByName(from));
    }

    private static void registerTasks(final Project project, final SourceSet tests) {
        project.getTasks().register(TEST_TASK, Test.class, test -> {
            test.setGroup("verification");
            test.setDescription("Runs the component written for testing's tests, standing in for each system.");
            test.setTestClassesDirs(tests.getOutput().getClassesDirs());
            test.setClasspath(tests.getRuntimeClasspath());
            test.useJUnitPlatform();
            test.doFirst(new CopyRedirects(project.getProjectDir(), tests.getOutput().getResourcesDir()));
        });
        project.getTasks().register(ADOPT_TASK, adopt -> {
            adopt.setGroup("verification");
            adopt.setDescription("Adopts the component written for testing into " + ADOPTED + ", to commit.");
            adopt.doLast(new AdoptTests(new File(project.getProjectDir(), GENERATED),
                    new File(project.getProjectDir(), ADOPTED)));
        });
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
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("stand-ins"));
        dependencies.add(tests.getRuntimeOnlyConfigurationName(), versions.getProperty("h2"));
    }

    // The dependencies local start listed beside the component, added when its class path is resolved, so the list can
    // change after the build is configured; RestAssured among them, at the version this build can run
    private static void addListed(final Project project, final SourceSet main, final SourceSet tests) {
        project.getConfigurations().getByName(tests.getImplementationConfigurationName()).withDependencies(each -> {
            final File listed = folder(project, DEPENDENCIES);
            if (listed.isFile()) {
                listedIn(listed, project, main).forEach(line -> each.add(project.getDependencies().create(line)));
            }
        });
    }

    // The listed dependencies, RestAssured and its JsonPath at the version the build's Groovy and Java run
    private static Stream<String> listedIn(final File listed, final Project project, final SourceSet main) {
        return linesOf(listed).stream().map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith(RestAssuredChoice.JSON_PATH))
                .flatMap(line -> line.startsWith(REST_ASSURED)
                        ? RestAssuredChoice.withJsonPath(RestAssuredChoice.of(project, main, versions()))
                        : Stream.of(line));
    }

    private static List<String> linesOf(final File file) {
        try {
            return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't read " + file, e);
        }
    }

    private static Properties versions() {
        final Properties read = new Properties();
        try (InputStream in = AirgapTests.class.getResourceAsStream(DEPENDENCIES_FILE)) {
            read.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't read the component's test dependencies", e);
        }
        return read;
    }
}
