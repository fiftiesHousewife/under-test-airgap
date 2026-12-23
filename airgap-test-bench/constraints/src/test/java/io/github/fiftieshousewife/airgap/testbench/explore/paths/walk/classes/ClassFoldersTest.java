package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClassFoldersTest {

    private static final String NAME = "io/github/fiftieshousewife/airgap/testbench/explore/paths/walk/classes/"
            + "ClassFoldersTest";

    @Test
    @DisplayName("A jar's class is found as a folder's is, its other version under META-INF left out")
    void findsAJarsClassesButNotItsOtherVersions(@TempDir final Path folder) throws IOException {
        final Path jar = jarOf(folder.resolve("own.jar"), "META-INF/versions/11/" + NAME + ".class", NAME + ".class");
        assertThat(ClassFolders.found(Collections.singletonList(jar)).get(NAME)).hasToString("/" + NAME + ".class");
    }

    @Test
    @DisplayName("A class two jars hold is the first jar's, as the class path gives it")
    void takesTheFirstJarsClass(@TempDir final Path folder) throws IOException {
        final Path first = jarOf(folder.resolve("first.jar"), NAME + ".class");
        final Path second = jarOf(folder.resolve("second.jar"), NAME + ".class");
        assertThat(ClassFolders.found(Arrays.asList(first, second)).get(NAME).toUri().toString())
                .contains("first.jar");
    }

    private static Path jarOf(final Path jar, final String... entries) throws IOException {
        try (OutputStream out = Files.newOutputStream(jar); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (final String entry : entries) {
                added(zip, entry);
            }
        }
        return jar;
    }

    private static void added(final ZipOutputStream zip, final String entry) throws IOException {
        zip.putNextEntry(new ZipEntry(entry));
        try (InputStream bytes = ClassFoldersTest.class.getResourceAsStream("ClassFoldersTest.class")) {
            final byte[] all = new byte[64 * 1024];
            int read = bytes.read(all);
            while (read > 0) {
                zip.write(all, 0, read);
                read = bytes.read(all);
            }
        }
        zip.closeEntry();
    }
}
