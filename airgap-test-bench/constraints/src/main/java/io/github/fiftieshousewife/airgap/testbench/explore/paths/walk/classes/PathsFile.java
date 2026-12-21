package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Reads a paths file: its {@link PathsStamp} first, then the paths, the classes they hold resolved through the
 * reader's own class loader. A file whose stamp differs from the one expected is blocked, so stale paths are written
 * again rather than solved from.
 */
public final class PathsFile {

    private PathsFile() {
    }

    /**
     * @param expected the stamp of the classes and path reading the reader works with
     * @param loader the class loader the paths' classes are resolved through first
     * @return the paths, as the writer wrote them
     * @throws IOException if the file can't be read, or was stamped for other classes
     * @throws ClassNotFoundException if a class the paths hold can't be found
     */
    @SuppressFBWarnings(value = "OBJECT_DESERIALIZATION",
            justification = "Reads the paths file the walk wrote for this run, in the test bench's own folder")
    public static Object read(final Path file, final String expected, final ClassLoader loader)
            throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file))) {
            @Override
            protected Class<?> resolveClass(final ObjectStreamClass d) throws IOException, ClassNotFoundException {
                try {
                    return Class.forName(d.getName(), false, loader);
                } catch (ClassNotFoundException e) {
                    return super.resolveClass(d);
                }
            }
        }) {
            final String stamp = in.readUTF();
            if (!stamp.equals(expected)) {
                throw new IOException(String.format(Locale.ROOT, "The paths file %s was read from other classes, or"
                        + " by another version of path reading: write it again, and start the application again if"
                        + " its classes changed", file));
            }
            return in.readObject();
        }
    }
}
