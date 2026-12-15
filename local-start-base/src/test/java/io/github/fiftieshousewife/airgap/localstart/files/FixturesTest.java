package io.github.fiftieshousewife.airgap.localstart.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Before the component is adopted, each kept file is read from testing/; once it is, from its fixtures, where there is
// one, with Gradle's src/characterization-tests and Maven's src/test/resources/airgap each counting as adopted.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own temporary folder")
class FixturesTest {

    private static final String ADOPTED = "app/src/characterization-tests/resources/airgap";

    @TempDir
    File root;

    private File write(final String path, final String text) throws IOException {
        final File file = new File(root, path);
        TextFiles.write(file, text);
        return file;
    }

    @Test
    void readsTheOldFoldersUntilTheComponentIsAdopted() throws IOException {
        final File schema = write("testing/airgap-schemas/orders.sql", "CREATE TABLE orders (id INT);\n");
        write("src/test/resources/airgap/orders/answers.json", "{}");
        final Fixtures notAdopted = Fixtures.of(root, null);
        assertAll(
                () -> assertThat(notAdopted.areAdopted()).isFalse(),
                () -> assertThat(notAdopted.schema("orders")).isEqualTo(schema),
                () -> assertThat(notAdopted.answers("orders"))
                        .isEqualTo(new File(root, "testing/airgap-stand-ins/orders.json")),
                () -> assertThat(notAdopted.of("orders")).isNull());
    }

    @Test
    void readsEachAdoptedFixtureWhereThereIsOne() throws IOException {
        final File module = new File(root, "app");
        final File kept = write(ADOPTED + "/orders/changelog.sql", Fixtures.KEPT_HEADER);
        write(ADOPTED + "/rates/changelog.sql", "-- changeset airgap:create-table-x\n");
        final File procedures = new File(root, ADOPTED + "/orders/procedures");
        Files.createDirectories(procedures.toPath());
        write("app/pom.xml", "<project/>");
        final File maven = new File(root, "maven");
        write("maven/pom.xml", "<project/>");
        write("maven/src/test/resources/airgap/rates/answers.json", "{}");
        final Fixtures gradle = Fixtures.of(root, module);
        assertAll(
                () -> assertThat(gradle.schema("orders")).isEqualTo(kept),
                () -> assertThat(gradle.schema("rates")).isEqualTo(new File(root, "testing/airgap-schemas/rates.sql")),
                () -> assertThat(gradle.procedures("orders")).isEqualTo(procedures),
                () -> assertThat(gradle.rows("orders"))
                        .isEqualTo(new File(root, "testing/airgap-schemas/orders.rows.sql")),
                () -> assertThat(Fixtures.of(root, maven).answers("rates"))
                        .isEqualTo(new File(maven, "src/test/resources/airgap/rates/answers.json")));
    }
}
