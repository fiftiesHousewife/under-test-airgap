package example.airgap.examples;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.gradle.testkit.runner.GradleRunner;

// Runs one example build, copied to a folder of its own, and reads its report's summary, without the report's own
// path, which differs from run to run.
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "COMMAND_INJECTION"},
        justification = "The examples, Maven and the folders are the ones this repo's build names")
final class ExampleRuns {

    private static final Pattern REPORT_NAME = Pattern.compile("\\{\"report\":\"[^\"]*\",");
    private ExampleRuns() {
    }

    static Path copy(final String example, final Path to) throws IOException {
        final Path from = Paths.get(System.getProperty("airgap.examples"), example);
        final String version = System.getProperty("airgap.examples.version");
        final String port = FreePorts.of(to);
        final UnaryOperator<String> filled = text -> text.replace("@airgap.version@", version)
                .replace("@airgap.port@", port);
        try (Stream<Path> files = Files.walk(from)) {
            for (final Path file : (Iterable<Path>) files::iterator) {
                if (!from.relativize(file).startsWith("approved")) {
                    copyOne(file, to.resolve(from.relativize(file).toString()), filled);
                }
            }
        }
        return to;
    }

    private static void copyOne(final Path file, final Path target, final UnaryOperator<String> filled)
            throws IOException {
        if (Files.isDirectory(file)) {
            Files.createDirectories(target);
        } else {
            final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            Files.write(target, filled.apply(text).getBytes(StandardCharsets.UTF_8));
        }
    }

    static String gradle(final Path build) throws IOException {
        run(build, "test");
        return summary(build.resolve("build/airgap/test/calls-summary.json"));
    }

    // Runs the tasks and any other arguments in the copy, on the examples' JDK, with this build's airgap
    static void run(final Path build, final String... arguments) throws IOException {
        final String javaHome = System.getProperty("airgap.examples.javaHome").replace('\\', '/');
        Files.write(build.resolve("gradle.properties"),
                ("org.gradle.java.home=" + javaHome + "\n").getBytes(StandardCharsets.UTF_8));
        final List<String> all = new ArrayList<>(Arrays.asList(arguments));
        all.addAll(Arrays.asList("--stacktrace", "-PairgapRepository=" + System.getProperty("airgap.examples.repo"),
                "-PairgapVersion=" + System.getProperty("airgap.examples.version")));
        final String testKit = System.getProperty("airgap.testKit");
        final GradleRunner runner = testKit == null ? GradleRunner.create()
                : GradleRunner.create().withTestKitDir(new File(testKit));
        runner.withProjectDir(build.toFile()).forwardOutput().withArguments(all).build();
    }

    static String maven(final Path build) throws IOException, InterruptedException {
        final ProcessBuilder maven = new ProcessBuilder(Arrays.asList(
                new File(System.getProperty("airgap.examples.mavenHome"), "bin/mvn").getAbsolutePath(), "-B", "test",
                "-Dmaven.repo.local=" + System.getProperty("airgap.examples.mavenRepo")))
                .directory(build.toFile()).redirectErrorStream(true)
                .redirectOutput(build.resolve("build.log").toFile());
        maven.environment().put("JAVA_HOME", System.getProperty("airgap.examples.javaHome"));
        maven.environment().remove("MAVEN_OPTS");
        final Process run = maven.start();
        if (!run.waitFor(15, TimeUnit.MINUTES)) {
            run.destroyForcibly().waitFor();
        }
        return summary(build.resolve("target/airgap/surefire-default-test/calls-summary.json"));
    }

    private static String summary(final Path file) throws IOException {
        final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return REPORT_NAME.matcher(text).replaceFirst("{");
    }

    // The approved summary, written first if this run approves; empty if there's none yet.
    static String approved(final String example, final String tool, final String made) throws IOException {
        return approvedIn(example, tool + "-calls-summary.json", made);
    }

    // The approved file of that name, written first if this run approves; empty if there's none yet.
    static String approvedIn(final String example, final String name, final String made) throws IOException {
        final Path file = Paths.get(System.getProperty("airgap.examples"), example, "approved", name);
        if (Boolean.getBoolean("airgap.examples.approve")) {
            Files.createDirectories(Objects.requireNonNull(file.getParent()));
            Files.write(file, made.getBytes(StandardCharsets.UTF_8));
        }
        return Files.exists(file) ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : "";
    }
}
