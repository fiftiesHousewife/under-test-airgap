package io.github.fiftieshousewife.airgap.maven;

import java.util.regex.Pattern;
import org.apache.maven.model.Dependency;
import org.apache.maven.project.MavenProject;

// Which test frameworks a module's tests surely have, judged by its own dependencies, as Maven has read them before
// resolving any: what they bring in turn isn't known yet.
final class TestFrameworks {

    private static final String SPRING_BOOT_TEST_STARTER = "spring-boot-starter-test";
    private static final Pattern BEFORE_2_4 = Pattern.compile("^(?:[01]\\.|2\\.[0-3](?!\\d))");

    private TestFrameworks() {
    }

    static boolean usesTestNg(final MavenProject project) {
        return project.getDependencies().stream().anyMatch(dependency -> "org.testng".equals(dependency.getGroupId()));
    }

    // JUnit 4 is on the tests' class path if the module names it, or JUnit 5's engine for it, or a Spring Boot test
    // starter older than 2.4, which brought it. Elsewhere Surefire can't load a JUnit 4 listener, even on the JUnit
    // Platform, where the platform's own listener names each test instead.
    static boolean hasJUnit4(final MavenProject project) {
        return project.getDependencies().stream().anyMatch(TestFrameworks::bringsJUnit4);
    }

    private static boolean bringsJUnit4(final Dependency dependency) {
        if ("junit".equals(dependency.getGroupId()) || "org.junit.vintage".equals(dependency.getGroupId())) {
            return true;
        }
        return SPRING_BOOT_TEST_STARTER.equals(dependency.getArtifactId())
                && beforeSpringBoot24(dependency.getVersion());
    }

    // version: as the module's pom or its parent's dependency management gives it; false if it isn't a number
    private static boolean beforeSpringBoot24(final String version) {
        return version != null && BEFORE_2_4.matcher(version).find();
    }
}
