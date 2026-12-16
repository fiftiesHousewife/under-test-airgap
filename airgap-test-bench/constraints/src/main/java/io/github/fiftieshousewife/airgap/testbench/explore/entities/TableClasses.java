package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.files.StreamBytes;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

// The paths of the class files on a class path that may carry a JPA Table annotation: those whose bytes hold the
// annotation's name, javax's or jakarta's, found without reading each class. A place that can't be read is passed by.
final class TableClasses {

    private static final String MARK = "persistence/Table;";
    private static final String CLASS = ".class";

    private TableClasses() {
    }

    static List<String> on(final List<File> places) {
        return places.stream().flatMap(place -> readableOrNone(place).stream()).collect(Collectors.toList());
    }

    private static List<String> readableOrNone(final File place) {
        try {
            return place.isDirectory() ? inFolder(place.toPath()) : inJar(place);
        } catch (IOException | UncheckedIOException unreadable) {
            return Collections.emptyList();
        }
    }

    private static List<String> inFolder(final Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(each -> each.toString().endsWith(CLASS)).filter(TableClasses::marked)
                    .map(each -> folder.relativize(each).toString().replace(File.separatorChar, '/'))
                    .collect(Collectors.toList());
        }
    }

    private static boolean marked(final Path file) {
        try {
            return holds(Files.readAllBytes(file));
        } catch (IOException unreadable) {
            return false;
        }
    }

    private static List<String> inJar(final File jar) throws IOException {
        if (!jar.isFile()) {
            return Collections.emptyList();
        }
        try (ZipFile zip = new ZipFile(jar)) {
            return zip.stream().filter(entry -> entry.getName().endsWith(CLASS))
                    .filter(entry -> holds(bytesOf(zip, entry))).map(ZipEntry::getName).collect(Collectors.toList());
        }
    }

    private static byte[] bytesOf(final ZipFile zip, final ZipEntry entry) {
        try (InputStream in = zip.getInputStream(entry)) {
            return StreamBytes.all(in);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    // A class file's bytes read one character each keep every byte, so the mark is found as text
    static boolean holds(final byte[] bytes) {
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(MARK);
    }
}
