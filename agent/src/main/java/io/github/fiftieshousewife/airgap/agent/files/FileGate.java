package io.github.fiftieshousewife.airgap.agent.files;

import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.ProjectFolders;
import io.github.fiftieshousewife.airgap.agent.Target;
import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;

/**
 * Where the file hooks send their calls; reads go on to {@link ReadGate}. A write inside the project's folders, by the
 * build tool or by the agent goes ahead unchecked. Anything else is reported, or refused when the settings say
 * {@code file_writes: refuse}, as an unwritable folder would refuse it. Loaded by the bootstrap class loader, like
 * {@link Gate}. Writes through a secure directory stream come here through {@link SecureStreamGate}.
 */
public final class FileGate {

    private static final int RANDOM_ACCESS_FILE_WRITE_MODE_BIT = 2;

    private FileGate() {
    }

    /**
     * {@code FileOutputStream} is opening a file, by its path as given, to write over it or append to it.
     *
     * @return the file to count as this JVM's own once the open succeeds (see {@link WrittenFiles}), or {@code null}
     */
    public static String open(final String name, final boolean append) {
        write(name);
        return WrittenFiles.replacing(name, !append);
    }

    private static void write(final String name) {
        final Throwable refusal = refusal(name);
        if (refusal != null) {
            Gate.<RuntimeException>sneakyThrow(refusal);
        }
    }

    /**
     * {@code RandomAccessFile} is opening a file with the JDK's mode bits: to write, and read what is already there,
     * or else only to read.
     *
     * @return the file to count as this JVM's own once the open succeeds, or {@code null}
     */
    public static String randomAccess(final String name, final int mode) {
        final boolean writes = (mode & RANDOM_ACCESS_FILE_WRITE_MODE_BIT) != 0;
        if (writes) {
            write(name);
        }
        ReadGate.stream(name);
        return writes ? WrittenFiles.replacing(name, false) : null;
    }

    /**
     * {@code File} is deleting, making or renaming a file or folder, which answers {@code false} when refused.
     *
     * @param file the file
     * @return true if refused, so the change is skipped
     */
    public static boolean change(final File file) {
        return file != null && refusal(file.getPath()) != null;
    }

    /**
     * {@code File} is creating a file, which fails with {@code IOException} when refused.
     *
     * @return the file to count as this JVM's own once it's made, or {@code null}
     */
    public static String create(final File file) {
        final Throwable refusal = refusal(file.getPath());
        if (refusal != null) {
            Gate.<RuntimeException>sneakyThrow(new IOException(refusal.getMessage(), refusal));
        }
        return WrittenFiles.replacing(file.getPath(), false);
    }

    /**
     * The default file system is opening a channel: to write, append or delete on close, and to read if asked too;
     * or else only to read.
     *
     * @return the file to count as this JVM's own once the channel is open, or {@code null}
     */
    public static String channel(final Path path, final Set<?> options) {
        if (options == null || !opensToChange(options)) {
            ReadGate.path(path);
            return null;
        }
        path(path);
        if (options.contains(StandardOpenOption.READ)) {
            ReadGate.path(path);
        }
        return WrittenFiles.replacing(String.valueOf(path), options.contains(StandardOpenOption.TRUNCATE_EXISTING));
    }

    /**
     * The default file system is creating, deleting, moving, copying to or linking a path, which fails with
     * {@link AccessDeniedException} when refused.
     */
    public static void path(final Path path) {
        if (path == null) {
            return;
        }
        final String text = path.toString();
        final Throwable refusal = refusal(text);
        if (refusal != null) {
            final AccessDeniedException denied = new AccessDeniedException(text, null, refusal.getMessage());
            denied.initCause(refusal);
            Gate.<RuntimeException>sneakyThrow(denied);
        }
    }

    private static boolean opensToChange(final Set<?> options) {
        return options.contains(StandardOpenOption.WRITE) || options.contains(StandardOpenOption.APPEND)
                || options.contains(StandardOpenOption.DELETE_ON_CLOSE);
    }

    // Returns what to throw if the write is refused, or null if it may go ahead
    private static Throwable refusal(final String path) {
        Gate.stopIfProbing(Kind.FILE_WRITE);
        final Decider current = Gate.currentDecider();
        if (current == null || Gate.isDeciding() || path == null) {
            return null;
        }
        final String absolute = toDecide(current, path);
        return absolute == null ? null : Gate.refusal(Kind.FILE_WRITE, Target.ofFile(absolute));
    }

    // The write's absolute path, or null if it's in the project or the agent's or build tool's own: worked out with the
    // gate closed to the agent's own work.
    private static String toDecide(final Decider current, final String path) {
        Gate.decidingStarts();
        try {
            final String absolute = ProjectFolders.absolute(path);
            final boolean theirOwn = current.isProjects(absolute)
                    || OwnCalls.isOwnCall(current, new Throwable().getStackTrace());
            return theirOwn ? null : absolute;
        } finally {
            Gate.decidingEnds();
        }
    }
}
