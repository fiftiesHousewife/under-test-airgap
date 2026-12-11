package io.github.fiftieshousewife.airgap.dialects;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.data.TableCsv;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// The dialect rules run in the application's JVM from a class loader that can't see the java.sql module, so a class
// naming one of its types fails there with a NoClassDefFoundError, and only when that code runs, as a catch block's
// does once something is thrown. The cases, run only in this repo's tests on a real database, may name them
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folder this repo's own classes were compiled to")
class SeenFromTheApplicationTest {

    @Test
    void noClassOutsideTheCasesNamesAJavaSqlType() throws IOException, URISyntaxException {
        final Path classes = Paths.get(TableCsv.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (Stream<Path> all = Files.walk(classes)) {
            final List<String> naming = all.filter(path -> path.toString().endsWith(".class"))
                    .filter(path -> !classes.relativize(path).toString().contains("dialects/cases/"))
                    .filter(SeenFromTheApplicationTest::namesJavaSql)
                    .map(path -> classes.relativize(path).toString()).collect(Collectors.toList());
            assertThat(naming).isEmpty();
        }
    }

    private static boolean namesJavaSql(final Path path) {
        try {
            return new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1).contains("java/sql/");
        } catch (final IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
