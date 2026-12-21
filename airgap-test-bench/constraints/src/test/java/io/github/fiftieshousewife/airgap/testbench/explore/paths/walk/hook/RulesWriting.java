package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import com.fasterxml.jackson.databind.JsonNode;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

// Path reading run on one endpoint in a JVM of its own, as a trial runs it: a deep stack, a JFR recording of its first
// two minutes, and a time limit. Its log is beside the files it writes
final class RulesWriting {

    private static final long MOST_SECONDS = 150;

    private RulesWriting() {
    }

    @SuppressFBWarnings(value = {"COMMAND_INJECTION", "PATH_TRAVERSAL_IN"},
            justification = "A test run by hand: it starts this JVM's own java on the files its cases file names")
    static Path rules(final TrialCases cases, final JsonNode endpoint, final Path paths)
            throws IOException, InterruptedException {
        final Process run = new ProcessBuilder(command(cases, endpoint, paths))
                .redirectErrorStream(true)
                .redirectOutput(new File(paths + ".log"))
                .start();
        if (!run.waitFor(MOST_SECONDS, TimeUnit.SECONDS)) {
            run.destroyForcibly();
            throw new IllegalStateException(String.format(Locale.ROOT, "path reading took over %d s: see %s.log",
                    MOST_SECONDS, paths));
        }
        if (run.exitValue() != 0) {
            throw new IllegalStateException(String.format(Locale.ROOT, "path reading failed: see %s.log", paths));
        }
        return WritePathsProgram.rulesFile(paths.toString());
    }

    private static List<String> command(final TrialCases cases, final JsonNode endpoint, final Path paths) {
        final List<String> out = new ArrayList<>(Arrays.asList(
                new File(System.getProperty("java.home"), "bin/java").getPath(),
                "-Xss64m",
                "-Xmx8g",
                String.format(Locale.ROOT, "-XX:StartFlightRecording=duration=120s,filename=%s.jfr", paths),
                String.format(Locale.ROOT, "-D%s=%s", WritePathsProgram.LIMITS_PROPERTY, cases.limits()),
                "-cp",
                System.getProperty("java.class.path"),
                WritePathsProgram.class.getName(),
                cases.file("classFolders").toString(),
                endpoint.path("owner").asText(),
                endpoint.path("method").asText(),
                endpoint.path("descriptor").asText(),
                paths.toString()));
        if (cases.has("agentReport")) {
            out.add(cases.file("agentReport").toString());
        }
        return out;
    }
}
