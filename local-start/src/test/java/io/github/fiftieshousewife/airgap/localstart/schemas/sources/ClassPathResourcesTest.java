package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The places an application's classes come from are read from its start's command (its class path, a war it is
// given, its project's resources), and the files wanted are read from folders, archives and the jars inside a war.
class ClassPathResourcesTest {

    private static byte[] zip(final String name, final byte[] content) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content);
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }

    private static void write(final Path root, final String name, final byte[] content) throws IOException {
        final Path file = root.resolve(name);
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(content);
        }
    }

    @Test
    void readsFoldersArchivesAndTheJarsInsideAWar(@TempDir final Path root) throws IOException {
        final byte[] mapping = "<hibernate-mapping/>".getBytes(StandardCharsets.UTF_8);
        write(root, "app.war", zip("WEB-INF/lib/domain.jar", zip("com/example/Order.hbm.xml", mapping)));
        write(root, "classes/com/example/Line.hbm.xml", mapping);
        write(root, "src/main/resources/application.properties", "a=b".getBytes(StandardCharsets.UTF_8));
        final List<File> places = Places.of(Arrays.asList("java", "-cp", root.resolve("classes") + File.pathSeparator
                + root.resolve("missing"), "-jar", "runner.jar", root.resolve("app.war").toString()), root.toFile());
        final List<String> found = ClassPathResources.of(places, name -> name.endsWith(".hbm.xml")
                || name.endsWith(".properties")).stream().map(Resource::getName).collect(Collectors.toList());
        assertAll(
                () -> assertThat(places).containsExactly(root.resolve("classes").toFile(),
                        root.resolve("app.war").toFile(), root.resolve("src/main/resources").toFile()),
                () -> assertThat(found).containsExactly("com/example/Line.hbm.xml", "com/example/Order.hbm.xml",
                        "application.properties"));
    }
}
