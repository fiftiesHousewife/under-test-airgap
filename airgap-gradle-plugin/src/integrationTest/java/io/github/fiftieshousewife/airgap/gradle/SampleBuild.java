package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.gradle.testkit.runner.GradleRunner;

// Writes the sample build: one class that makes a host lookup, and one JUnit 4 test that makes another; with the
// plugin, or without it, for the try-it init script.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Test code: the paths come from this build")
final class SampleBuild {

    private static final String MAIN_CLASS = "package sample;\n"
            + "public class Main {\n"
            + "    public static void main(String[] args) {\n"
            + "        try {\n"
            + "            java.net.InetAddress.getByName(\"sample-main.invalid\");\n"
            + "        } catch (java.net.UnknownHostException e) {\n"
            + "            System.out.println(e.getMessage());\n"
            + "        }\n"
            + "    }\n"
            + "}\n";
    private static final String TEST_CLASS = "package sample;\n"
            + "public class SampleTest {\n"
            + "    @org.junit.Test\n"
            + "    public void lookupIsRefused() {\n"
            + "        try {\n"
            + "            java.net.InetAddress.getByName(\"sample-test.invalid\");\n"
            + "            org.junit.Assert.fail(\"the lookup went ahead\");\n"
            + "        } catch (java.net.UnknownHostException e) {\n"
            + "            org.junit.Assert.assertTrue(e.getMessage(), e.getMessage().contains(\"airgap\"));\n"
            + "        }\n"
            + "    }\n"
            + "}\n";

    private SampleBuild() {
    }

    static void write(final Path folder, final String jdk, final boolean withPlugin) throws IOException {
        final String repo = repo();
        // Without the plugin, the init script reads where the agent is from system properties. TestKit on Gradle 5
        // and 6 doesn't pass -D arguments on to init scripts, so they go on the Gradle daemon's own command line.
        final String forInitScript = withPlugin ? "" : "org.gradle.jvmargs=-Dairgap.repository=" + repo
                + " -Dairgap.version=" + System.getProperty("airgap.it.version") + " -Dairgap.project=sample.\n";
        write(folder, "gradle.properties", "org.gradle.java.home=" + jdk.replace("\\", "/") + "\n" + forInitScript);
        write(folder, "settings.gradle", "pluginManagement { repositories { maven { url '" + repo + "' } } }\n"
                + "rootProject.name = 'sample'\n");
        write(folder, "build.gradle", withPlugin ? buildScript(repo) : plainBuildScript(repo));
        write(folder, "src/main/java/sample/Main.java", MAIN_CLASS);
        write(folder, "src/test/java/sample/SampleTest.java", TEST_CLASS);
    }

    // The sample on the JUnit Platform, without the plugin: a test whose lookup is refused, and a disabled one that
    // makes another and then fails
    static void writeJupiter(final Path folder, final String jdk) throws IOException {
        write(folder, jdk, false);
        Files.delete(folder.resolve("src/test/java/sample/SampleTest.java"));
        write(folder, "build.gradle", "plugins { id 'java' }\n"
                + "repositories { maven { url '" + repo() + "' } }\n"
                + "dependencies { testImplementation files(" + jars("airgap.it.jupiter") + ") }\n"
                + "test { useJUnitPlatform() }\n");
        write(folder, "src/test/java/sample/JupiterTest.java", JupiterSample.TEST_CLASS);
    }

    private static String buildScript(final String repo) {
        return "plugins {\n"
                + "    id 'java'\n"
                + "    id 'io.github.fiftieshousewife.airgap' version '"
                + System.getProperty("airgap.it.version") + "'\n"
                + "}\n"
                + "repositories { maven { url '" + repo + "' } }\n"
                + "dependencies { testImplementation files(" + junitJars() + ") }\n"
                + "airgap { packages.add('sample.') }\n"
                + "task runSample(type: JavaExec) {\n"
                + "    classpath = sourceSets.main.runtimeClasspath\n"
                + "    if (org.gradle.util.GradleVersion.current() >= org.gradle.util.GradleVersion.version('6.4')) {\n"
                + "        mainClass.set('sample.Main')\n"
                + "    } else {\n"
                + "        main = 'sample.Main'\n"
                + "    }\n"
                + "}\n";
    }

    private static String plainBuildScript(final String repo) {
        return "plugins { id 'java' }\n"
                + "repositories { maven { url '" + repo + "' } }\n"
                + "dependencies { testImplementation files(" + junitJars() + ") }\n"
                // Set after the init script has added the agent, as many builds do: it must not drop it.
                + "test { jvmArgs = ['-Xmx256m'] }\n";
    }

    static String junitJars() {
        return jars("airgap.it.junit");
    }

    // The jars a system property lists, as a Groovy list's items
    private static String jars(final String property) {
        final StringBuilder junit = new StringBuilder();
        for (final String jar : System.getProperty(property).split(File.pathSeparator)) {
            junit.append(junit.length() == 0 ? "" : ", ").append('\'').append(jar.replace("\\", "/")).append('\'');
        }
        return junit.toString();
    }

    // A runner of the sample on that Gradle, or the one running these tests for "current": a distribution from the
    // folder airgap.it.distributions names if it holds one, and in the TestKit folder airgap.testKit names, if any
    static GradleRunner runner(final Path sample, final String gradle) {
        final GradleRunner runner = inTestKit().withProjectDir(sample.toFile()).forwardOutput();
        if ("current".equals(gradle)) {
            return runner;
        }
        final String distributions = System.getProperty("airgap.it.distributions");
        final File local = distributions == null ? null : new File(distributions, "gradle-" + gradle + "-bin.zip");
        return local != null && local.isFile() ? runner.withGradleDistribution(local.toURI())
                : runner.withGradleVersion(gradle);
    }

    private static GradleRunner inTestKit() {
        final String testKit = System.getProperty("airgap.testKit");
        return testKit == null ? GradleRunner.create() : GradleRunner.create().withTestKitDir(new File(testKit));
    }

    static String repo() {
        return uri(System.getProperty("airgap.it.repo"));
    }

    private static String uri(final String path) {
        return new File(path).toURI().toString();
    }

    static void write(final Path folder, final String path, final String text) throws IOException {
        final Path file = folder.resolve(path);
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }
}
