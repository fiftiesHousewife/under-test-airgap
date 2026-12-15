package io.github.fiftieshousewife.airgap.gradle;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.Properties;
import org.gradle.api.JavaVersion;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.result.DependencyResult;
import org.gradle.api.artifacts.result.ResolvedDependencyResult;
import org.gradle.api.artifacts.result.UnresolvedDependencyResult;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;

// The RestAssured the generated tests send with. RestAssured runs only on the Groovy it was built on, and a build's
// BOM, such as Spring Boot 4's, can pin another, so the Groovy the build would pin chooses the row of the table in
// airgap-test-dependencies.properties: found by resolving Groovy at no real version on a copy of the application's
// class path, where only a BOM or a rule can change it. With none pinned, the newest row the tests' Java runs.
final class RestAssuredChoice {

    static final String JSON_PATH = "io.rest-assured:json-path:";
    private static final String NO_VERSION = "0";
    private static final List<String> GROOVIES = Arrays.asList("org.apache.groovy:groovy",
            "org.codehaus.groovy:groovy");
    private static final List<String> NEWEST_FIRST = Arrays.asList("groovy5", "groovy4", "groovy3", "groovy2");

    private RestAssuredChoice() {
    }

    static String of(final Project project, final SourceSet main, final Properties table) {
        final Optional<String> pinned = pinnedGroovy(project, main);
        if (pinned.isPresent() && table.containsKey("restassured.groovy" + pinned.get())) {
            return coordinatesIn(table.getProperty("restassured.groovy" + pinned.get()));
        }
        final JavaVersion java = project.getExtensions().getByType(JavaPluginExtension.class).getTargetCompatibility();
        return NEWEST_FIRST.stream().map(row -> table.getProperty("restassured." + row))
                .filter(row -> row != null && java.compareTo(JavaVersion.toVersion(row.split(" ")[1])) >= 0)
                .findFirst().map(RestAssuredChoice::coordinatesIn).orElse(table.getProperty("restassured"));
    }

    // The major version of the Groovy the build pins for the application, if it pins one
    // RestAssured and its JsonPath, at the same version: JsonPath reaches only RestAssured's run time, and the
    // generated Explored reads the explorer's behaviours with it
    static Stream<String> withJsonPath(final String restAssured) {
        return Stream.of(restAssured, JSON_PATH + restAssured.substring(restAssured.lastIndexOf(':') + 1));
    }

    static Optional<String> pinnedGroovy(final Project project, final SourceSet main) {
        final Configuration probe = project.getConfigurations()
                .getByName(main.getRuntimeClasspathConfigurationName()).copyRecursive();
        GROOVIES.forEach(groovy -> probe.getDependencies()
                .add(project.getDependencies().create(groovy + ":" + NO_VERSION)));
        return probe.getIncoming().getResolutionResult().getAllDependencies().stream()
                .map(RestAssuredChoice::versionOf).filter(Optional::isPresent).map(Optional::get)
                .filter(version -> !NO_VERSION.equals(version)).map(version -> version.split("\\.")[0]).findFirst();
    }

    // The version of Groovy a dependency resolved or was tried at, if it is Groovy
    private static Optional<String> versionOf(final DependencyResult dependency) {
        final String requested = dependency.getRequested().getDisplayName();
        if (GROOVIES.stream().noneMatch(groovy -> requested.startsWith(groovy + ":"))) {
            return Optional.empty();
        }
        if (dependency instanceof ResolvedDependencyResult) {
            return Optional.ofNullable(((ResolvedDependencyResult) dependency).getSelected().getModuleVersion())
                    .map(module -> module.getVersion());
        }
        final String attempted = ((UnresolvedDependencyResult) dependency).getAttempted().getDisplayName();
        return Optional.of(attempted.substring(attempted.lastIndexOf(':') + 1));
    }

    private static String coordinatesIn(final String row) {
        return row.split(" ")[0];
    }
}
