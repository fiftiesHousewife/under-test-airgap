package io.github.fiftieshousewife.airgap.agent.files.advice;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.io.File;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the start of {@code File.createTempFile(prefix, suffix, directory)}, which the other
 * {@code createTempFile} reaches and which creates its file without {@code createNewFile}. With no directory, the file
 * goes in the temporary folder, which is the project's. The file made, under a name of its own, is this JVM's.
 */
public final class TempFileAdvice {

    private TempFileAdvice() {
    }

    @Advice.OnMethodEnter
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "Names the file the code under test is creating, to check it; opens nothing")
    static void enter(@Advice.Argument(0) final String prefix, @Advice.Argument(2) final File directory) {
        if (directory != null) {
            FileGate.create(new File(directory, prefix));
        }
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Return final File made, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.made(made, thrown == null);
    }
}
