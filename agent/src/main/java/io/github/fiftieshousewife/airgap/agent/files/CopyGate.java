package io.github.fiftieshousewife.airgap.agent.files;

import java.io.File;
import java.nio.file.Path;

/**
 * Where the hooks that copy, move or link a file send their calls. Each writes where the file goes, decided by
 * {@link FileGate}, and reads the file it starts from, decided by {@link ReadGate}: copying {@code ~/.kube/config} into
 * the temporary folder and reading the copy is a read of {@code ~/.kube/config}. A copy or move that succeeds makes a
 * file holding only what was read, so reading it back goes ahead. The write is decided first, as the self-check's file
 * probes expect. Loaded by the bootstrap class loader, like {@link io.github.fiftieshousewife.airgap.agent.Gate Gate}.
 */
public final class CopyGate {

    private CopyGate() {
    }

    /**
     * The default file system is copying a file to another path.
     *
     * @return the copy, to count as this JVM's own once made
     */
    public static String copy(final Path source, final Path target) {
        FileGate.path(target);
        ReadGate.path(source);
        return WrittenFiles.replacing(String.valueOf(target), true);
    }

    /**
     * The default file system is moving a file to another path, which deletes it where it was.
     *
     * @return where it goes, to count as this JVM's own once moved
     */
    public static String move(final Path source, final Path target) {
        FileGate.path(source);
        FileGate.path(target);
        ReadGate.path(source);
        return WrittenFiles.replacing(String.valueOf(target), true);
    }

    /**
     * The default file system is making a link to a file, whose target, for a symbolic link, is beside the link when
     * relative. Reading the link reads that file.
     */
    public static void link(final Path link, final Path target, final boolean symbolic) {
        FileGate.path(link);
        if (link != null && target != null) {
            ReadGate.path(symbolic && !target.isAbsolute() ? link.resolveSibling(target) : target);
        }
    }

    /**
     * {@code File} is renaming a file, which answers {@code false} when refused.
     *
     * @param file the file
     * @param destination its new name
     * @return true if refused, so the rename is skipped
     */
    public static boolean rename(final File file, final File destination) {
        return FileGate.change(file) || FileGate.change(destination) || ReadGate.refuses(file);
    }
}
