package io.github.fiftieshousewife.airgap.agent;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Locale;

/**
 * What a JVM ran with, in {@code calls-run.json} beside its report: the mode in force, the settings file read, what
 * the settings allow, and the agent's own jar with when it was built. The agent prints nothing, so the build tool's
 * plugin prints this after each run, and a CI step can fail on any mode but {@code refuse}: a mode switched off, or an
 * allow list grown wide, is then seen in every run and not only by whoever reads the settings file. Written in every
 * mode, {@code off} too, before any hook is in place. A file that can't be written is left out: the report is what
 * must be writable.
 */
public final class RunFile {

    private RunFile() {
    }

    /** @param settings the settings the JVM starts with */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    public static void write(final Settings settings) {
        final Path file = fileFor(settings.getReport());
        try {
            final Path folder = file.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.write(file, (text(settings) + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException unwritable) {
            // Left out: the run goes on, and the plugin prints nothing for it
        }
    }

    // calls-run.json beside calls.jsonl
    static Path fileFor(final Path report) {
        return Summary.beside(report, "-run.json");
    }

    static String text(final Settings settings) {
        final Path read = settings.getSettingsFile();
        final String jar = ownJar();
        return new Json().field("mode", settings.getMode().name().toLowerCase(Locale.ROOT))
                .field("kind", settings.getRun())
                .field("settings_file", read == null ? null : read.toAbsolutePath().toString())
                .array("allow", settings.getAllowlist().getEntries()).field("agent_jar", jar)
                .field("agent_built", built(jar)).toString();
    }

    // The agent's own jar, from where this class was loaded; null outside a jar, as in the agent's own tests
    static String ownJar() {
        final URL own = RunFile.class.getResource("RunFile.class");
        final String shown = own == null ? "" : own.toString();
        final int inside = shown.indexOf("!/");
        return shown.startsWith("jar:file:") && inside > 0
                ? Paths.get(URI.create(shown.substring("jar:".length(), inside))).toString() : null;
    }

    // When the jar was last written, so a run on an application started before the agent was built again can be told
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The jar this class was loaded from")
    private static String built(final String jar) {
        return jar == null ? null : Instant.ofEpochMilli(new File(jar).lastModified()).toString();
    }
}
