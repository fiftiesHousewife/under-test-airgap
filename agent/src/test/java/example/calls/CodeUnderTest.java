package example.calls;

import io.github.fiftieshousewife.airgap.agent.files.CopyGate;
import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.io.File;
import java.nio.file.Path;
import java.util.Set;

// Calls the file gates as the hooks would from inside the JDK, on behalf of code outside the agent: the gates let the
// agent's own calls through undecided, so the gates' tests make theirs from here.
public final class CodeUnderTest {

    private CodeUnderTest() {
    }

    public static String copy(final Path source, final Path target) {
        return CopyGate.copy(source, target);
    }

    public static String move(final Path source, final Path target) {
        return CopyGate.move(source, target);
    }

    public static void link(final Path link, final Path target, final boolean symbolic) {
        CopyGate.link(link, target, symbolic);
    }

    public static boolean rename(final File file, final File destination) {
        return CopyGate.rename(file, destination);
    }

    public static String channel(final Path path, final Set<?> options) {
        return FileGate.channel(path, options);
    }

    public static String open(final String name, final boolean append) {
        return FileGate.open(name, append);
    }

    public static String randomAccess(final String name, final int mode) {
        return FileGate.randomAccess(name, mode);
    }

    // The hook's exit: the write its start allowed has finished, and succeeded or not
    public static void finished(final String file, final boolean succeeded) {
        WrittenFiles.written(file, succeeded);
    }
}
