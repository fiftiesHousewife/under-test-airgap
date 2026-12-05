package io.github.fiftieshousewife.airgap.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// The try-it script for Maven runs only the jars it fetched into a folder of its own. A stand-in mvnw plays Maven:
// asked to copy an artifact, it writes a file of that name; otherwise it keeps its arguments.
@Timeout(value = 2, unit = TimeUnit.MINUTES)
class TryItScriptTest {

    private static final String VERSION = "9.9.9";
    private static final String[] JARS = {
        "airgap-maven-extension-9.9.9.jar", "airgap-agent-9.9.9.jar", "airgap-junit-9.9.9.jar",
    };
    private static final String STAND_IN_MAVEN = String.join("\n",
            "out=''; artifact=''",
            "for each in \"$@\"; do case \"$each\" in",
            "  -DoutputDirectory=*) out=\"${each#-DoutputDirectory=}\";;",
            "  -Dartifact=*) artifact=\"${each#-Dartifact=}\";;",
            "esac; done",
            "if [ -n \"$out\" ]; then",
            "  name=\"$(echo \"$artifact\" | cut -d: -f2)-$(echo \"$artifact\" | cut -d: -f3).jar\"",
            "  echo fetched > \"$out/$name\"",
            "else",
            "  printf '%s\\n' \"$@\" > ran.txt",
            "fi", "");

    private static Path write(final Path file, final String text) throws IOException {
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        return Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    // Runs the script in a project whose mvnw is the stand-in, with the temporary folder given; its exit value
    private static int run(final Path project, final Path temporary, final String sums)
            throws IOException, InterruptedException {
        write(project.resolve("mvnw"), STAND_IN_MAVEN);
        final ProcessBuilder script = new ProcessBuilder("sh", System.getProperty("airgap.it.tryIt"), "test")
                .directory(project.toFile()).redirectErrorStream(true)
                .redirectOutput(project.resolve("script.log").toFile());
        script.environment().put("TMPDIR", temporary.toString());
        script.environment().put("AIRGAP_VERSION", VERSION);
        script.environment().remove("AIRGAP_JARS");
        script.environment().put("AIRGAP_SHA256", sums);
        return script.start().waitFor();
    }

    private static String read(final Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    @Test
    void aJarPlantedInTheOldSharedFolderIsNotRun(@TempDir final Path root) throws IOException, InterruptedException {
        final Path planted = root.resolve("tmp/airgap-maven-" + VERSION);
        for (final String jar : JARS) {
            write(planted.resolve(jar), "planted");
        }

        final int exit = run(root.resolve("project"), root.resolve("tmp"), "");

        final String ran = read(root.resolve("project/ran.txt"));
        assertAll(
                () -> assertThat(exit).isZero(),
                () -> assertThat(ran).contains(JARS).doesNotContain(planted.toString()),
                () -> assertThat(new File(root.toFile(), "tmp").list()).as("the script's own folder is removed")
                        .containsExactly("airgap-maven-" + VERSION));
    }

    @Test
    void aJarWhoseSumIsNotListedIsNotRun(@TempDir final Path root) throws IOException, InterruptedException {
        Files.createDirectories(root.resolve("tmp"));
        final Path sums = write(root.resolve("sums.txt"), "0000  " + JARS[0] + "\n");

        final int exit = run(root.resolve("project"), root.resolve("tmp"), sums.toString());

        assertAll(
                () -> assertThat(exit).isEqualTo(1),
                () -> assertThat(root.resolve("project/ran.txt")).doesNotExist(),
                () -> assertThat(read(root.resolve("project/script.log"))).contains("doesn't list for it: not run"));
    }
}
