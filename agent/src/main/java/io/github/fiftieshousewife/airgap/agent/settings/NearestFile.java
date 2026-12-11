package io.github.fiftieshousewife.airgap.agent.settings;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The nearest settings file: in the folder the JVM starts in, or else the nearest folder above it, up to the build's
 * root, so each module of a build of several finds the build's own file unless it has one of its own. Folders are
 * compared with any links resolved, as build tools give the root.
 */
public final class NearestFile {

    private NearestFile() {
    }

    /**
     * @param file the settings file's path, relative to each folder tried
     * @param start the folder the JVM starts in
     * @param root the build's root folder
     * @return the file, or {@code null} if no folder has one
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The engineer running the build names the root folder, on their own machine")
    public static Path of(final Path file, final String start, final String root) {
        final Path top = real(Paths.get(root));
        Path folder = real(Paths.get(start));
        while (folder != null) {
            final Path found = folder.resolve(file);
            if (Files.isRegularFile(found)) {
                return found;
            }
            folder = folder.startsWith(top) && !folder.equals(top) ? folder.getParent() : null;
        }
        return null;
    }

    private static Path real(final Path folder) {
        try {
            return folder.toRealPath();
        } catch (IOException unresolved) {
            return folder.toAbsolutePath().normalize();
        }
    }
}
