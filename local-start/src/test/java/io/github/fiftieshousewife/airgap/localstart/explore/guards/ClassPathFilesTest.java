package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClassPathFilesTest {

    private static final int JARS = 200;
    private static final int LOOKUPS = 2000;

    @TempDir
    Path folder;

    private File classes(final String name, final String path, final String content) throws IOException {
        final Path file = folder.resolve(name).resolve(path);
        Files.createDirectories(folder.resolve(name).resolve(path.substring(0, path.lastIndexOf('/'))));
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        return folder.resolve(name).toFile();
    }

    private File jar(final String name, final String path, final String content) throws IOException {
        final File jar = folder.resolve(name).toFile();
        try (OutputStream out = Files.newOutputStream(jar.toPath()); ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(path));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return jar;
    }

    private static String read(final ClassPathFiles files, final String path) {
        return files.apply(path).map(bytes -> new String(bytes, StandardCharsets.UTF_8)).orElse("none");
    }

    @Test
    void readsAClassFileFromAFolder() throws IOException {
        assertThat(read(new ClassPathFiles(Arrays.asList(classes("main", "a/B.class", "folder"))), "a/B.class"))
                .isEqualTo("folder");
    }

    @Test
    void readsAClassFileFromAJar() throws IOException {
        assertThat(read(new ClassPathFiles(Arrays.asList(jar("app.jar", "a/B.class", "jar"))), "a/B.class"))
                .isEqualTo("jar");
    }

    @Test
    void readsTheFirstPlaceThatHoldsIt() throws IOException {
        assertThat(read(new ClassPathFiles(Arrays.asList(folder.resolve("missing").toFile(),
                jar("first.jar", "a/B.class", "first"), classes("second", "a/B.class", "second"))), "a/B.class"))
                .isEqualTo("first");
    }

    @Test
    void readsNothingThatIsNotThere() throws IOException {
        assertThat(read(new ClassPathFiles(Arrays.asList(classes("main", "a/B.class", "folder"),
                jar("app.jar", "a/B.class", "jar"))), "a/C.class")).isEqualTo("none");
    }

    @Test
    void readsNothingFromAFileThatIsNotAJar() throws IOException {
        final File broken = folder.resolve("broken.jar").toFile();
        Files.write(broken.toPath(), "not a jar".getBytes(StandardCharsets.UTF_8));

        assertThat(read(new ClassPathFiles(Arrays.asList(broken)), "a/B.class")).isEqualTo("none");
    }

    @Test
    void readsNothingOutsideTheFolder() throws IOException {
        classes("outside", "a/B.class", "outside");

        assertThat(read(new ClassPathFiles(Arrays.asList(classes("main", "x/Y.class", "inside"))),
                "../outside/a/B.class")).isEqualTo("none");
    }

    // Each field's type is looked for, String and the like included, which no jar of the application holds: a jar's
    // names are read once, so a class that isn't there is passed by without opening every jar again
    @Test
    void findsNothingQuicklyOnAClassPathOfManyJars() throws IOException {
        final List<File> jars = new ArrayList<>();
        for (int each = 0; each < JARS; each++) {
            jars.add(jar("lib" + each + ".jar", "lib" + each + "/A.class", "a"));
        }
        final ClassPathFiles files = new ClassPathFiles(jars);

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            for (int each = 0; each < LOOKUPS; each++) {
                files.apply("java/lang/Missing" + each + ".class");
            }
        });
    }
}
