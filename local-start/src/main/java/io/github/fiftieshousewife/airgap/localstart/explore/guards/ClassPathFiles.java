package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** The bytes of each class file on a class path, by its path in a folder or jar of it, the first place first. */
public final class ClassPathFiles implements Function<String, Optional<byte[]>> {

    private static final int BUFFER = 8192;
    private final List<File> places;
    private final Map<String, Optional<byte[]>> read = new HashMap<>();

    /** @param places the class path's folders and jars, in order */
    public ClassPathFiles(final List<File> places) {
        this.places = new ArrayList<>(places);
    }

    @Override
    public Optional<byte[]> apply(final String path) {
        return read.computeIfAbsent(path, this::first);
    }

    private Optional<byte[]> first(final String path) {
        return places.stream().map(place -> in(place, path)).filter(Optional::isPresent).map(Optional::get)
                .findFirst();
    }

    // The class file in one place; empty if it isn't there or can't be read
    private static Optional<byte[]> in(final File place, final String path) {
        try {
            return place.isDirectory() ? inFolder(place, path) : inJar(place, path);
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }

    // A path that climbs out of the folder is read as not there
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A class file's path, from a class name, kept inside the class path's folder")
    private static Optional<byte[]> inFolder(final File folder, final String path) throws IOException {
        if (path.contains("..")) {
            return Optional.empty();
        }
        final File file = new File(folder, path);
        return file.isFile() ? Optional.of(Files.readAllBytes(file.toPath())) : Optional.empty();
    }

    private static Optional<byte[]> inJar(final File jar, final String path) throws IOException {
        if (!jar.isFile()) {
            return Optional.empty();
        }
        try (ZipFile zip = new ZipFile(jar)) {
            final ZipEntry entry = zip.getEntry(path);
            return entry == null ? Optional.empty() : Optional.of(readAll(zip.getInputStream(entry)));
        }
    }

    private static byte[] readAll(final InputStream in) throws IOException {
        try (InputStream open = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            final byte[] buffer = new byte[BUFFER];
            for (int got = open.read(buffer); got > 0; got = open.read(buffer)) {
                out.write(buffer, 0, got);
            }
            return out.toByteArray();
        }
    }
}
