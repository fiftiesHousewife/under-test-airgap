package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TableClassesTest {

    @TempDir
    Path folder;

    private File jar(final String... entries) throws IOException, URISyntaxException {
        final File jar = folder.resolve("app.jar").toFile();
        try (OutputStream out = Files.newOutputStream(jar.toPath()); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (final String entry : entries) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write(Files.readAllBytes(TestClasses.folder().get(0).toPath().resolve(entry)));
                zip.closeEntry();
            }
        }
        return jar;
    }

    @Test
    void findsTheBytesThatHoldTheTableAnnotationsNameAtAnyPlace() {
        final byte[] mark = "persistence/Table;".getBytes(StandardCharsets.UTF_8);
        final byte[] within = "xxLjakarta/persistence/Table;".getBytes(StandardCharsets.UTF_8);

        assertAll(
                () -> assertThat(TableClasses.holds(mark)).isTrue(),
                () -> assertThat(TableClasses.holds(within)).isTrue(),
                () -> assertThat(TableClasses.holds("persistence/Table".getBytes(StandardCharsets.UTF_8))).isFalse(),
                () -> assertThat(TableClasses.holds(new byte[0])).isFalse());
    }

    @Test
    void findsTheTablesClassesInAFolderAndNoOtherClass() throws URISyntaxException {
        final List<String> found = TableClasses.on(TestClasses.folder());

        assertAll(
                () -> assertThat(found).contains(TestClasses.FIXTURES + "TermLoan.class",
                        TestClasses.FIXTURES + "Member.class"),
                () -> assertThat(found).doesNotContain(TestClasses.FIXTURES + "Terms.class",
                        TestClasses.FIXTURES + "Owned.class", TestClasses.FIXTURES + "Amortization.class"));
    }

    // A place not on the disk is passed by, so the rest of the class path is still read
    @Test
    void findsTheTablesClassesInAJarAndPassesByAPlaceThatIsNotThere() throws IOException, URISyntaxException {
        final File jar = jar(TestClasses.FIXTURES + "TermLoan.class", TestClasses.FIXTURES + "Terms.class");

        assertThat(TableClasses.on(Arrays.asList(new File(folder.toFile(), "gone.jar"), jar)))
                .isEqualTo(Collections.singletonList(TestClasses.FIXTURES + "TermLoan.class"));
    }
}
