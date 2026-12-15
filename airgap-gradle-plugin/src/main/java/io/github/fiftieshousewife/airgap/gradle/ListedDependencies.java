package io.github.fiftieshousewife.airgap.gradle;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.file.FileCollection;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.api.tasks.testing.Test;

// The characterizationTests source set's dependencies beyond its own: RestAssured, at the version this build can run,
// which every behaviours' test sends with; and the others the test bench listed beside the component, such as
// Liquibase. Gradle works out a configuration's dependencies as it plans the tasks, before airgapTestBench writes the
// list in the same build, so they go on the compile and test tasks' class paths instead, as files read again each time
// the task asks for them.
final class ListedDependencies {

    private static final String REST_ASSURED = "io.rest-assured:";

    private ListedDependencies() {
    }

    static void add(final Project project, final SourceSet main, final SourceSet tests) {
        final FileCollection listed = project.files((Callable<Object>) () -> resolved(project, main));
        project.getTasks().named(tests.getCompileJavaTaskName(), JavaCompile.class)
                .configure(compile -> compile.setClasspath(tests.getCompileClasspath().plus(listed)));
        project.getTasks().named(CharacterizationTests.TEST_TASK, Test.class)
                .configure(test -> test.setClasspath(test.getClasspath().plus(listed)));
    }

    private static Configuration resolved(final Project project, final SourceSet main) {
        final File listed = CharacterizationTests.folder(project, CharacterizationTests.DEPENDENCIES);
        final Stream<String> lines = listed.isFile() ? listedIn(listed) : Stream.empty();
        final String restAssured = RestAssuredChoice.of(project, main, CharacterizationTests.versions());
        final Dependency[] each = Stream.concat(RestAssuredChoice.withJsonPath(restAssured), lines)
                .map(line -> project.getDependencies().create(line)).toArray(Dependency[]::new);
        return project.getConfigurations().detachedConfiguration(each);
    }

    private static Stream<String> listedIn(final File listed) {
        return linesOf(listed).stream().map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith(REST_ASSURED));
    }

    private static List<String> linesOf(final File file) {
        try {
            return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't read " + file, e);
        }
    }
}
