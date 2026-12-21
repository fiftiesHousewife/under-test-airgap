package example.airgap;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Fresh JVMs of the same version as the tests', started with the agent attached (the agent under test allows starting
 * java), and what each did: its exit code and everything it printed.
 */
@SuppressFBWarnings(value = "COMMAND_INJECTION", justification = "Starts the test JVM's own java program")
public final class JavaRuns {

    private JavaRuns() {
    }

    public static final class Result {
        public final int exitCode;
        public final String output;

        Result(final int exitCode, final String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }

    // The running JVM's java program
    public static String java() {
        return new File(new File(System.getProperty("java.home"), "bin"), "java").getPath();
    }

    // java -version, with the agent attached and given these settings
    static Result runJava(final String agentSettings) throws IOException, InterruptedException {
        final String agent = "-javaagent:" + System.getProperty("airgap.test.agent") + "=" + agentSettings;
        return run(java(), agent, "-version");
    }

    /**
     * Runs a main class on the tests' class path, with the agent attached as the test bench attaches it: on the boot
     * class path too.
     *
     * @param main the class whose main method runs
     * @param agentSettings the agent's settings, such as {@code report=calls.jsonl;run=test-bench}
     * @param arguments the main method's arguments
     * @return the JVM's exit code
     * @throws IOException if the JVM can't be started or read
     * @throws InterruptedException if the test is stopped while it waits
     */
    public static int exitCodeOf(final Class<?> main, final String agentSettings, final String... arguments)
            throws IOException, InterruptedException {
        final String agent = System.getProperty("airgap.test.agent");
        final List<String> command = new ArrayList<>(Arrays.asList(java(), "-Xbootclasspath/a:" + agent,
                "-javaagent:" + agent + "=" + agentSettings, "-cp", System.getProperty("java.class.path"),
                main.getName()));
        command.addAll(Arrays.asList(arguments));
        return run(command.toArray(new String[0])).exitCode;
    }

    public static Result run(final String... command) throws IOException, InterruptedException {
        final Process process = new ProcessBuilder(Arrays.asList(command)).redirectErrorStream(true).start();
        final String output = read(process.getInputStream());
        process.waitFor(30, TimeUnit.SECONDS);
        return new Result(process.exitValue(), output);
    }

    private static String read(final InputStream in) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[4096];
        for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
            out.write(buffer, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
