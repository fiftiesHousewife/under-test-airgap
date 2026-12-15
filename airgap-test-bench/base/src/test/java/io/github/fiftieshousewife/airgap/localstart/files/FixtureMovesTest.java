package io.github.fiftieshousewife.airgap.localstart.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Once the component is adopted, each file kept under testing/ moves into its fixture, and the emptied folders go; a
// file its fixture already holds is deleted, and one whose fixture differs stays for a person to merge.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own temporary folder")
class FixtureMovesTest {

    private static final String FIXTURES = "src/characterization-tests/resources/airgap/";
    private static final String SCHEMA = "CREATE TABLE orders (id INT);\n";

    @TempDir
    File root;

    private void write(final String path, final String text) throws IOException {
        TextFiles.write(new File(root, path), text);
    }

    private String read(final String path) throws IOException {
        return TextFiles.read(new File(root, path));
    }

    @Test
    void movesEachKeptFileIntoItsFixture() throws IOException {
        write("testing/airgap-schemas/orders.sql", SCHEMA);
        write("testing/airgap-schemas/orders.rows.sql", "INSERT INTO orders VALUES (1);\n");
        write("testing/airgap-procedures/orders/total.json", "{\"procedure\": \"total\"}\n");
        write("testing/airgap-stand-ins/rates.json", "{}\n");
        Files.createDirectories(root.toPath().resolve("src/characterization-tests"));
        final List<String> rows = FixtureMoves.moved(root, Fixtures.of(root, null));
        assertAll(
                () -> assertThat(rows).hasSize(4).allMatch(row -> row.startsWith("[~] moved ")),
                () -> assertThat(read(FIXTURES + "orders/changelog.sql")).isEqualTo(Fixtures.KEPT_HEADER + SCHEMA),
                () -> assertThat(read(FIXTURES + "orders/rows.sql")).startsWith("INSERT"),
                () -> assertThat(read(FIXTURES + "orders/procedures/total.json")).contains("total"),
                () -> assertThat(read(FIXTURES + "rates/answers.json")).isEqualTo("{}\n"),
                () -> assertThat(new File(root, "testing")).isEmptyDirectory());
    }

    @Test
    void deletesWhatItsFixtureHoldsAndLeavesWhatDiffers() throws IOException {
        write("testing/airgap-schemas/orders.sql", SCHEMA);
        write(FIXTURES + "orders/changelog.sql", "-- liquibase formatted sql\n-- an older header\n\n"
                + Fixtures.KEPT_CHANGESET + "\n" + SCHEMA + "\n-- changeset airgap:add-column-orders-placed\n");
        write("testing/airgap-stand-ins/rates.json", "{\"answers\": []}\n");
        write(FIXTURES + "rates/answers.json", "{}\n");
        final List<String> rows = FixtureMoves.moved(root, Fixtures.of(root, null));
        assertAll(
                () -> assertThat(rows.get(0)).startsWith("[~] deleted "),
                () -> assertThat(rows.get(1)).startsWith("[!] ").endsWith("merge what it needs into the fixture and"
                        + " delete it"),
                () -> assertThat(new File(root, "testing/airgap-schemas")).doesNotExist(),
                () -> assertThat(new File(root, "testing/airgap-stand-ins/rates.json")).exists());
    }

    @Test
    void movesNothingUntilTheComponentIsAdopted() throws IOException {
        write("testing/airgap-schemas/orders.sql", SCHEMA);
        assertThat(FixtureMoves.moved(root, Fixtures.of(root, null))).isEmpty();
    }
}
