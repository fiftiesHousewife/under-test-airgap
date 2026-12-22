package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * A flight recording of one solve, with the JDK's profiling settings, written to the file the solve's {@code jfr}
 * setting holds once the solve ends, so its time can be read method by method. Started through reflection, as the
 * solver is built for Java 8 and runs in whatever JDK the application has; where that JDK has no flight recorder,
 * nothing is recorded.
 */
public final class SolveRecording implements AutoCloseable {

    private static final String RECORDING = "jdk.jfr.Recording";
    private final Object recording;
    private final Path file;

    private SolveRecording(final Object recording, final Path file) {
        this.recording = recording;
        this.file = file;
    }

    /**
     * @param file where the recording goes, or null for none
     * @return a recording started, or one that records nothing
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "Writes where the solve's own settings ask, from a request the test bench sent")
    public static SolveRecording started(final String file) {
        if (file == null) {
            return new SolveRecording(null, null);
        }
        try {
            final Class<?> configuration = Class.forName("jdk.jfr.Configuration");
            final Object profile = configuration.getMethod("getConfiguration", String.class).invoke(null, "profile");
            final Object recording = Class.forName(RECORDING).getConstructor(configuration).newInstance(profile);
            recording.getClass().getMethod("start").invoke(recording);
            return new SolveRecording(recording, Paths.get(file));
        } catch (ReflectiveOperationException | LinkageError e) {
            return new SolveRecording(null, null);
        }
    }

    /** @return whether a recording is running */
    public boolean isRecording() {
        return recording != null;
    }

    /** @return where the recording goes, as the solve's report says it, or nothing where none is running */
    public Optional<String> describe() {
        return isRecording() ? Optional.of("recording the solve to " + file) : Optional.empty();
    }

    @Override
    public void close() throws ReflectiveOperationException {
        if (recording == null) {
            return;
        }
        final Method dump = recording.getClass().getMethod("dump", Path.class);
        dump.invoke(recording, file);
        recording.getClass().getMethod("close").invoke(recording);
    }
}
