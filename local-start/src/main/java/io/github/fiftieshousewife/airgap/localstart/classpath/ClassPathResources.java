package io.github.fiftieshousewife.airgap.localstart.classpath;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Reads the files wanted from the places an application's classes come from: folders, and archives (jars and wars),
 * with the jars inside an archive (a war's WEB-INF/lib, a Spring Boot jar's BOOT-INF/lib), so a mapping file in a
 * module's jar inside a war is found. Each file is read whole up to a megabyte, and passed over if larger.
 */
public final class ClassPathResources {

    private static final int MOST_BYTES = 1 << 20;
    private static final int DEEPEST = 16;

    private ClassPathResources() {
    }

    /**
     * @param places folders and archives
     * @param wanted whether a file, by its path in its place ({@code com/example/Order.hbm.xml}), is wanted
     * @return the wanted files, place by place
     * @throws IOException if a place can't be read
     */
    public static List<Resource> of(final List<File> places, final Predicate<String> wanted) throws IOException {
        final List<Resource> found = new ArrayList<>();
        for (final File place : places) {
            if (place.isDirectory()) {
                fromFolder(place.toPath(), wanted, found);
            } else if (place.isFile()) {
                try (ZipInputStream archive = new ZipInputStream(new FileInputStream(place))) {
                    fromArchive(archive, wanted, found);
                }
            }
        }
        return found;
    }

    private static void fromFolder(final Path folder, final Predicate<String> wanted, final List<Resource> found)
            throws IOException {
        try (Stream<Path> files = Files.walk(folder, DEEPEST)) {
            for (final Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                final String name = folder.relativize(file).toString().replace(File.separatorChar, '/');
                if (wanted.test(name) && Files.size(file) <= MOST_BYTES) {
                    found.add(new Resource(name, new String(Files.readAllBytes(file), charsetOf(name))));
                }
            }
        }
    }

    // An archive's wanted entries, and those of each jar inside it
    private static void fromArchive(final ZipInputStream archive, final Predicate<String> wanted,
            final List<Resource> found) throws IOException {
        for (ZipEntry entry = archive.getNextEntry(); entry != null; entry = archive.getNextEntry()) {
            if (entry.getName().endsWith(".jar")) {
                fromInner(new ZipInputStream(archive), wanted, found);
            } else if (wanted.test(entry.getName())) {
                read(archive, entry.getName(), found);
            }
        }
    }

    // A jar inside an archive's wanted entries; a jar inside that isn't opened
    private static void fromInner(final ZipInputStream jar, final Predicate<String> wanted, final List<Resource> found)
            throws IOException {
        for (ZipEntry entry = jar.getNextEntry(); entry != null; entry = jar.getNextEntry()) {
            if (wanted.test(entry.getName())) {
                read(jar, entry.getName(), found);
            }
        }
    }

    // A class file's bytes are kept one character each, so they can be had back whole
    private static Charset charsetOf(final String name) {
        return name.endsWith(".class") ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8;
    }

    private static void read(final InputStream in, final String name, final List<Resource> found) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        for (int read = in.read(buffer); read >= 0 && bytes.size() <= MOST_BYTES; read = in.read(buffer)) {
            bytes.write(buffer, 0, read);
        }
        if (bytes.size() <= MOST_BYTES) {
            found.add(new Resource(name, new String(bytes.toByteArray(), charsetOf(name))));
        }
    }
}
