package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The bytes of each class file on a class path, by its path in a folder or jar of it, the first place first. Each
 * jar's names are read once, so a class no jar holds, such as one of the JDK's, is passed by without opening them.
 */
public final class ClassPathFiles implements Function<String, Optional<byte[]>> {

    private static final int BUFFER = 8192;
    private static final String CLASS = ".class";
    private final List<File> places;
    private final Map<String, Optional<byte[]>> read = new HashMap<>();
    private final Map<File, Set<String>> names = new HashMap<>();

    /** @param places the class path's folders and jars, in order */
    public ClassPathFiles(final List<File> places) {
        this.places = new ArrayList<>(places);
    }

    @Override
    public Optional<byte[]> apply(final String path) {
        return read.computeIfAbsent(path, this::first);
    }

    /**
     * @param packagePath a package's path, such as {@code org/example/loans}; empty for every package
     * @return the path of each class file in it or in a package under it, from every place on the class path
     */
    public Set<String> classesUnder(final String packagePath) {
        final Set<String> found = new TreeSet<>();
        for (final File place : places) {
            if (place.isDirectory()) {
                found.addAll(inFolderUnder(place, packagePath));
            } else {
                names.computeIfAbsent(place, ClassPathFiles::namesIn).stream()
                        .filter(name -> isUnder(name, packagePath)).forEach(found::add);
            }
        }
        return found;
    }

    private static boolean isUnder(final String name, final String packagePath) {
        return (packagePath.isEmpty() || name.startsWith(packagePath + "/")) && name.endsWith(CLASS);
    }

    private Optional<byte[]> first(final String path) {
        return places.stream().map(place -> in(place, path)).filter(Optional::isPresent).map(Optional::get)
                .findFirst();
    }

    // The class file in one place; empty if it isn't there or can't be read
    private Optional<byte[]> in(final File place, final String path) {
        try {
            if (place.isDirectory()) {
                return inFolder(place, path);
            }
            return names.computeIfAbsent(place, ClassPathFiles::namesIn).contains(path) ? inJar(place, path)
                    : Optional.empty();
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

    private static Set<String> inFolderUnder(final File folder, final String packagePath) {
        final Path root = folder.toPath();
        final Path start = root.resolve(packagePath);
        if (packagePath.contains("..") || !Files.isDirectory(start)) {
            return Collections.emptySet();
        }
        try (Stream<Path> walk = Files.walk(start)) {
            return walk.filter(file -> file.toString().endsWith(CLASS))
                    .map(file -> root.relativize(file).toString().replace(File.separatorChar, '/'))
                    .collect(Collectors.toSet());
        } catch (IOException unreadable) {
            return Collections.emptySet();
        }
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

    // The names a jar holds; none for a jar that isn't there or can't be read
    private static Set<String> namesIn(final File jar) {
        if (!jar.isFile()) {
            return Collections.emptySet();
        }
        try (ZipFile zip = new ZipFile(jar)) {
            final Set<String> held = new HashSet<>();
            zip.stream().forEach(entry -> held.add(entry.getName()));
            return held;
        } catch (IOException unreadable) {
            return Collections.emptySet();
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
