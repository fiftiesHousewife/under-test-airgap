package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

// The paths of the class files on a class path that may carry a JPA Table annotation: those whose bytes hold the
// annotation's name, javax's or jakarta's, found without reading each class. A place that can't be read is passed by.
final class TableClasses {

    private static final byte[] MARK = "persistence/Table;".getBytes(StandardCharsets.UTF_8);

    private TableClasses() {
    }

    static List<String> on(final List<File> places) {
        final List<String> found = new ArrayList<>();
        for (final File place : places) {
            try {
                found.addAll(place.isDirectory() ? inFolder(place.toPath()) : inJar(place));
            } catch (IOException unreadable) {
                continue;
            }
        }
        return found;
    }

    private static List<String> inFolder(final Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(each -> each.toString().endsWith(".class")).filter(TableClasses::marked)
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
        final List<String> found = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar)) {
            for (final Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements();) {
                final ZipEntry entry = entries.nextElement();
                if (entry.getName().endsWith(".class") && holds(ClassBytes.read(zip, entry))) {
                    found.add(entry.getName());
                }
            }
        }
        return found;
    }

    static boolean holds(final byte[] bytes) {
        for (int at = 0; at + MARK.length <= bytes.length; at++) {
            if (matchesAt(bytes, at)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAt(final byte[] bytes, final int at) {
        for (int each = 0; each < MARK.length; each++) {
            if (bytes[at + each] != MARK[each]) {
                return false;
            }
        }
        return true;
    }
}
