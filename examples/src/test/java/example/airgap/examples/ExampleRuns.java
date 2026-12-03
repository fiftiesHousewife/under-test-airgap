package example.airgap.examples;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.gradle.testkit.runner.GradleRunner;

// Runs one example build, copied to a folder of its own, and reads its report's summary, without the report's own
// path, which differs from run to run.
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "COMMAND_INJECTION"},
        justification = "The examples, Maven and the folders are the ones this repo's build names")
final class ExampleRuns {

    private ExampleRuns() {
    }

    static Path copy(final String example, final Path to) throws IOException {
        final Path from = Paths.get(System.getProperty("airgap.examples"), example);
        try (Stream<Path> files = Files.walk(from)) {
            for (final Path file : (Iterable<Path>) files::iterator) {
                copyOne(from, file, to.resolve(from.relativize(file).toString()));
            }
        }
        return to;
    }

    private static void copyOne(final Path from, final Path file, final Path target) throws IOException {
        if (Files.isDirectory(file)) {
            Files.createDirectories(target);
        } else if (!from.relativize(file).startsWith("approved")) {
            final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            Files.write(target, text.replace("@airgap.version@", System.getProperty("airgap.examples.version"))
                    .getBytes(StandardCharsets.UTF_8));
        }
    }

    static String gradle(final Path build) throws IOException {
        run(build, "test");
        return summary(build.resolve("build/airgap/test/calls-summary.json"));
    }

    // Runs the local-start loop, and reads the schema it inferred for the system, without the comments on its
    // evidence, which name lines of code and counts a reviewer reads but the approval needn't pin
    static String localStart(final Path build, final String system) throws IOException {
        loop(build);
        final Path schema = build.resolve("build/airgap/local-start/schemas/" + system + ".sql");
        return new String(Files.readAllBytes(schema), StandardCharsets.UTF_8).replaceAll("(?m)\\s*--.*$", "")
                .replaceAll("(?m)^\\s*\\n", "");
    }

    // The last line of the loop's explore log: its last start's summary, or how its replay of the approved behaviours
    // went
    static String replayed(final Path build) throws IOException {
        final List<String> log = Files.readAllLines(build.resolve("build/airgap/local-start/explore.jsonl"),
                StandardCharsets.UTF_8);
        return log.get(log.size() - 1);
    }

    // If this run approves, what the loop's last start answered becomes the example's kept behaviours
    static void approveBehaviours(final Path build, final String example) throws IOException {
        if (Boolean.getBoolean("airgap.examples.approve")) {
            Files.copy(build.resolve("build/airgap/local-start/behaviours.json"), Paths.get(
                    System.getProperty("airgap.examples"), example, "testing", "airgap-behaviours.json"),
                    StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // The example's files for another run, such as on a real database, over the copy, with its approved schema kept
    static Path overlaid(final Path build, final String example, final String variant) throws IOException {
        final Path examples = Paths.get(System.getProperty("airgap.examples"), example);
        copy(example + "/" + variant, build);
        final Path kept = build.resolve("testing/airgap-schemas");
        Files.createDirectories(kept);
        try (Stream<Path> files = Files.list(examples.resolve("approved"))) {
            final List<Path> schemas = files.filter(each -> each.toString().endsWith(".sql"))
                    .collect(Collectors.toList());
            for (final Path schema : schemas) {
                Files.copy(schema, kept.resolve(examples.resolve("approved").relativize(schema).toString()));
            }
        }
        return build;
    }

    static void loop(final Path build) throws IOException {
        run(build, "airgapLocalStart");
    }

    private static void run(final Path build, final String task) throws IOException {
        final String javaHome = System.getProperty("airgap.examples.javaHome").replace('\\', '/');
        Files.write(build.resolve("gradle.properties"),
                ("org.gradle.java.home=" + javaHome + "\n").getBytes(StandardCharsets.UTF_8));
        GradleRunner.create().withProjectDir(build.toFile()).forwardOutput().withArguments(task, "--stacktrace",
                "-PairgapRepository=" + System.getProperty("airgap.examples.repo"),
                "-PairgapVersion=" + System.getProperty("airgap.examples.version")).build();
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
        return text.replaceFirst("\\{\"report\":\"[^\"]*\",", "{");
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
