package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.stream.Stream;
import lombok.Getter;

// The folder and log of one Postgres server in the loop's folder, held with a file lock for as long as the server
// runs. Two loops standing in for the same system at once so use different names: postgres-<system>, then
// postgres-<system>-2, and so on. A folder nobody holds is a finished or killed loop's: the server left running in
// it is stopped, its shared memory segment removed, and its data and server file deleted, before it is used again.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder, in the build folder")
final class ServerFolder implements Closeable {

    private static final int MOST = 9;

    @Getter
    private final File folder;
    @Getter
    private final File log;

    private final FileChannel lock;

    private ServerFolder(final FileChannel lock, final File loopFolder, final String name) {
        this.lock = lock;
        this.folder = new File(loopFolder, name);
        this.log = new File(loopFolder, name + ".log");
    }

    static ServerFolder free(final File loopFolder, final String system) throws IOException, InterruptedException {
        Files.createDirectories(loopFolder.toPath());
        for (int each = 1; each <= MOST; each++) {
            final String name = "postgres-" + system + (each == 1 ? "" : "-" + each);
            final FileChannel lock = held(new File(loopFolder, name + ".lock").toPath());
            if (lock != null) {
                return new ServerFolder(lock, loopFolder, name).cleared();
            }
        }
        throw new IOException(MOST + " local starts already stand in for " + system + " in " + loopFolder);
    }

    // The file, locked, or null when another loop, or another server of this one, holds it
    private static FileChannel held(final Path file) throws IOException {
        final FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            if (channel.tryLock() != null) {
                return channel;
            }
        } catch (OverlappingFileLockException heldHere) {
            // held by this JVM: treated as held by another
        }
        channel.close();
        return null;
    }

    private static void removed(final Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> all = Files.walk(folder)) {
            for (final Path each : (Iterable<Path>) all.sorted(Comparator.reverseOrder())::iterator) {
                Files.delete(each);
            }
        }
    }

    private ServerFolder cleared() throws IOException, InterruptedException {
        try {
            final File running = new File(folder, "data/postmaster.pid");
            LeftServer.stopped(running);
            LeftSegment.removedFor(running);
            removed(new File(folder, "data").toPath());
            Files.deleteIfExists(new File(folder, PostgresServer.SERVER_FILE).toPath());
            Files.createDirectories(folder.toPath());
            return this;
        } catch (IOException | InterruptedException failed) {
            close();
            throw failed;
        }
    }

    @Override
    public void close() throws IOException {
        lock.close();
    }
}
