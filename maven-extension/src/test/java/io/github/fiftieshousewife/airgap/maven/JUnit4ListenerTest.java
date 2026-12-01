package io.github.fiftieshousewife.airgap.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Path;
import java.util.Properties;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.Plugin;
import org.apache.maven.model.PluginExecution;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Surefire's JUnit 4 provider is given the listener that names each test, through its {@code listener} property, but
 * only where JUnit 4 is surely on the tests' class path: Surefire's JUnit Platform provider loads the listeners named
 * there too, and a test JVM with no JUnit 4 fails before running a test.
 */
class JUnit4ListenerTest {

    private static final String SUREFIRE = "org.apache.maven.plugins:maven-surefire-plugin";
    private static final String JUNIT4 = "junit:junit:4.13.2";

    @TempDir
    Path folder;

    // Guards a module whose Surefire has one execution with the configuration given, and the dependency named by its
    // group, artifact and version, and returns that execution.
    private PluginExecution guarded(final Xpp3Dom configuration, final String dependency) {
        final PluginExecution test = Sample.execution("default-test", configuration);
        final Plugin surefire = Sample.plugin(SUREFIRE, "3.6.1", null);
        surefire.addExecution(test);
        final MavenProject project = Sample.module(folder.toFile());
        project.getBuild().addPlugin(surefire);
        final String[] parts = dependency.split(":");
        final Dependency named = new Dependency();
        named.setGroupId(parts[0]);
        named.setArtifactId(parts[1]);
        named.setVersion(parts[2]);
        project.getModel().addDependency(named);
        TestPlugins.guard(project, Sample.guarding(folder.toFile(), new Properties()));
        return test;
    }

    private static Xpp3Dom listenerProperty(final Object configuration) {
        final Xpp3Dom properties = ((Xpp3Dom) configuration).getChild("properties");
        return properties == null ? null : properties.getChild("property");
    }

    private boolean namesTheListener(final String dependency) {
        return listenerProperty(guarded(null, dependency).getConfiguration()) != null;
    }

    @Test
    void namesTheListenerForJUnit4sOwnRunner() {
        final Xpp3Dom property = listenerProperty(guarded(null, JUNIT4).getConfiguration());

        assertAll(
                () -> assertThat(Configs.text(property, "name")).isEqualTo("listener"),
                () -> assertThat(Configs.text(property, "value")).isEqualTo(TestPlugins.JUNIT4_LISTENER));
    }

    @Test
    void keepsTheModulesOwnListenersAndAddsOnlyOnce() {
        final Xpp3Dom own = new Xpp3Dom("configuration");
        Configs.addToProperty(own, "listener", "com.example.TimingListener");
        Configs.addToProperty(own, "listener", "com.example.TimingListener");

        final PluginExecution test = guarded(own, JUNIT4);
        Configs.addToProperty((Xpp3Dom) test.getConfiguration(), "listener", TestPlugins.JUNIT4_LISTENER);

        assertThat(Configs.text(listenerProperty(test.getConfiguration()), "value"))
                .isEqualTo("com.example.TimingListener," + TestPlugins.JUNIT4_LISTENER);
    }

    @Test
    void leavesTestNgsListenersAlone() {
        assertThat(namesTheListener("org.testng:testng:7.10.2"))
                .as("TestNG's listener property names TestNG listeners").isFalse();
    }

    @Test
    void namesTheListenerOnlyWhereJUnit4IsSurelyThere() {
        assertAll(
                () -> assertThat(namesTheListener("org.junit.vintage:junit-vintage-engine:5.10.2"))
                        .as("the Vintage engine brings JUnit 4").isTrue(),
                () -> assertThat(namesTheListener("org.springframework.boot:spring-boot-starter-test:1.5.22.RELEASE"))
                        .as("Spring Boot 1's test starter brings JUnit 4").isTrue(),
                () -> assertThat(namesTheListener("org.springframework.boot:spring-boot-starter-test:2.3.12.RELEASE"))
                        .as("so does Spring Boot 2.3's").isTrue(),
                () -> assertThat(namesTheListener("org.springframework.boot:spring-boot-starter-test:2.4.0"))
                        .as("Spring Boot 2.4's test starter doesn't").isFalse(),
                () -> assertThat(namesTheListener("org.springframework.boot:spring-boot-starter-test:4.2.0"))
                        .as("nor does Spring Boot 4's").isFalse(),
                () -> assertThat(namesTheListener("org.junit.jupiter:junit-jupiter:6.0.1"))
                        .as("the JUnit Platform alone has no JUnit 4").isFalse(),
                () -> assertThat(namesTheListener("org.springframework.boot:spring-boot-starter-test:${boot}"))
                        .as("a version that isn't a number can't be judged").isFalse());
    }
}
