package io.github.fiftieshousewife.airgap.agent.jvmsettings;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

/**
 * The settings of the application's JVM that its code can read and a value it computes can depend on: the default
 * locale, for formats and for display, the default time zone and charset, and the system properties, those whose name
 * is a secret's, or whose value holds credentials, listed as hidden. The explorer judges a condition with these, not
 * its own JVM's, as a number's format depends on the locale. Written in {@code <report>-jvm-settings.jsonl} as a
 * request the explorer sent ends, with the request's id, the first time and each time they differ from those last
 * written, as an application may set them as it starts.
 * Kept only in a start by the test bench.
 */
public final class JvmSettings {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static volatile File file;
    private static final Object WRITING = new Object();
    private static String written;

    private JvmSettings() {
    }

    /**
     * Starts keeping the settings, for a start by the test bench.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: settings are kept only for {@code test-bench}
     */
    public static void open(final Path report, final String run) {
        synchronized (WRITING) {
            file = TestBenchFiles.beside(report, run, "jvm-settings");
            written = null;
        }
    }

    /** @param request the id of a request the explorer sent, as it ends on this thread */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    public static void ended(final String request) {
        final File into = file;
        if (into == null) {
            return;
        }
        OWN_WORK.starts();
        try {
            writeIfChanged(into, request);
        } catch (IOException | RuntimeException unwritable) {
            // Settings the agent can't keep leave the explorer's conditions on them undecided.
        } finally {
            OWN_WORK.ends();
        }
    }

    // The settings are read with no lock held, so requests ending together never wait on each other but to write
    private static void writeIfChanged(final File into, final String request) throws IOException {
        final String now = SettingsLine.settings().toString();
        synchronized (WRITING) {
            if (!now.equals(written)) {
                TestBenchFiles.append(into, SettingsLine.of(request).toString());
                written = now;
            }
        }
    }
}
