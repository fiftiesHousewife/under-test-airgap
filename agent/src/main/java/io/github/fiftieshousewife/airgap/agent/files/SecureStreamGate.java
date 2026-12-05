package io.github.fiftieshousewife.airgap.agent.files;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Where the hooks in the JDK's secure directory stream (on Unix) send their calls. A stream's methods are given paths
 * relative to its folder, so each stream's folder is kept while anything holds the stream; every stream is made after
 * the hooks are in place, so each is known. Each write is then decided by {@link FileGate}, by its absolute path.
 */
public final class SecureStreamGate {

    private static final Map<Object, Path> SECURE_STREAM_FOLDERS = Collections.synchronizedMap(new WeakHashMap<>());

    private SecureStreamGate() {
    }

    /**
     * A secure directory stream has been opened on a folder.
     *
     * @param stream the stream just opened, held weakly so it can still be collected
     * @param folder the folder its relative paths resolve against
     */
    public static void openedFolder(final Object stream, final Path folder) {
        if (stream != null && folder != null) {
            SECURE_STREAM_FOLDERS.put(stream, folder);
        }
    }

    /**
     * A secure directory stream is deleting or moving a path in its folder.
     *
     * @param stream the stream acting, whose folder {@link #openedFolder} noted
     * @param path the path, relative to the stream's folder unless absolute
     */
    public static void inFolder(final Object stream, final Path path) {
        FileGate.path(resolvedIn(stream, path));
    }

    /**
     * A secure directory stream is moving a path from its folder to another stream's: as any move, a read of the
     * file and a write where it was and where it goes.
     *
     * @param stream the stream moving it, whose folder {@link #openedFolder} noted
     * @param arguments the path moved, the stream it moves to, and its path there
     * @return where it goes, to count as this JVM's own once moved
     */
    public static String secureMove(final Object stream, final Object... arguments) {
        return CopyGate.move(resolvedIn(stream, (Path) arguments[0]), resolvedIn(arguments[1], (Path) arguments[2]));
    }

    /**
     * A secure directory stream is opening a channel in its folder.
     *
     * @param stream the stream opening it, whose folder {@link #openedFolder} noted
     * @param path the path, relative to the stream's folder unless absolute
     * @param options how it's opened
     * @return the file to count as this JVM's own once the channel is open, or {@code null}
     */
    public static String channelInFolder(final Object stream, final Path path, final Set<?> options) {
        return FileGate.channel(resolvedIn(stream, path), options);
    }

    private static Path resolvedIn(final Object stream, final Path path) {
        final Path folder = path == null || path.isAbsolute() ? null : SECURE_STREAM_FOLDERS.get(stream);
        return folder == null ? path : folder.resolve(path);
    }
}
