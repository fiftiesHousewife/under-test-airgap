package io.github.fiftieshousewife.airgap.testbench.fortesting;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The generated AirgapOutput, compiled with the class the test bench generates for an application's tests, as
// StartedThroughMainTest compiles it
class ApplicationOutputTest {

    // The application's console output goes to a file in the build's folder; with the property console, it stays put
    @Test
    void sendsTheConsoleToAFileUnlessToldToLeaveIt(@TempDir final Path folder)
            throws IOException, ReflectiveOperationException {
        final List<File> jars = StartedThroughMainTest.jars("2");
        final File classes = StartedThroughMainTest.compiled(folder, jars);
        final String written = "written by the application at " + System.nanoTime();
        final String kept = "kept on the console at " + System.nanoTime();
        consoleToFile(classes, jars, written);
        System.setProperty(ApplicationOutput.PROPERTY, "console");
        try {
            consoleToFile(classes, jars, kept);
        } finally {
            System.clearProperty(ApplicationOutput.PROPERTY);
        }
        assertThat(new String(Files.readAllBytes(new File("build", ApplicationOutput.FILE).toPath()),
                StandardCharsets.UTF_8)).contains(written).doesNotContain(kept);
    }

    // Calls the generated AirgapOutput.consoleToFile, writes the text to the console, and puts the console back
    @SuppressForbidden("Writes to the console the generated class sends to a file, and puts the console back")
    private static void consoleToFile(final File classes, final List<File> jars, final String text)
            throws IOException, ReflectiveOperationException {
        final PrintStream out = System.out;
        final PrintStream err = System.err;
        try (URLClassLoader loader = new URLClassLoader(StartedThroughMainTest.classPath(classes, jars), null)) {
            loader.loadClass("org.example.shop." + ApplicationOutput.NAME)
                    .getMethod(ApplicationOutput.CONSOLE_TO_FILE).invoke(null);
            System.err.print(text);
            System.err.flush();
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
    }
}
