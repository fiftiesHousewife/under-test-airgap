package io.github.fiftieshousewife.airgap.agent.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.ProjectFolders;
import java.io.File;
import java.nio.file.Path;

/**
 * The files this JVM made or wrote over whole, which hold only what it put there: reading one back goes ahead (see
 * {@link ReadGate}). A file counts only once the write that made it or wrote over it has succeeded, so a write that
 * was refused, failed or appended never makes a file readable. Each file hook's start hands its exit the file, as the
 * value its start returns, so nothing is kept between calls. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class WrittenFiles {

    private static final OwnWork OWN_WORK = Gate.ownWork();

    private WrittenFiles() {
    }

    // Returns the file, absolute, that a write that may go ahead is about to make, or to write over whole when over;
    // or null if it's there already and the write leaves what's in it, or the agent itself is writing
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The path the code under test writes, looked at")
    static String replacing(final String path, final boolean over) {
        if (path == null || Gate.isDeciding()) {
            return null;
        }
        OWN_WORK.starts();
        try {
            final String absolute = ProjectFolders.absolute(path);
            return over || !new File(absolute).exists() ? absolute : null;
        } finally {
            OWN_WORK.ends();
        }
    }

    /**
     * A file or folder has been made, or renamed to: what's there now is only what this JVM put there or read.
     *
     * @param file the file or folder
     * @param succeeded whether it was made
     */
    public static void made(final File file, final boolean succeeded) {
        if (succeeded && file != null) {
            written(replacing(file.getPath(), true), true);
        }
    }

    /**
     * A folder has been made through the default file system.
     *
     * @param folder the folder made, or {@code null}
     * @param succeeded whether it was made
     */
    public static void made(final Path folder, final boolean succeeded) {
        made(folder == null ? null : folder.toFile(), succeeded);
    }

    /**
     * A file hook's write has finished.
     *
     * @param file the file its start returned, or {@code null}
     * @param succeeded whether the write succeeded, so the file holds only what this JVM put there
     */
    public static void written(final String file, final boolean succeeded) {
        if (succeeded && file != null) {
            ReadGate.noteWritten(file);
        }
    }
}
