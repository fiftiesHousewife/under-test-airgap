package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The schema the loop infers for a system is written as a fixture beside the tests, then appended to as the loop
// finds more; a system whose schema the project keeps gets none.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The systems' names are the test's own")
class ChangelogFixturesTest {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"orders\", \"addresses\":"
            + " [\"db.example.invalid:5432\"], \"approach\": \"h2-in-dialect\", \"schema\": \"infer\"},"
            + " {\"id\": \"kept\", \"addresses\": [\"other.example.invalid:5432\"], \"approach\": \"h2-in-dialect\"}]}";
    private static final String CHANGELOG = "-- liquibase formatted sql\n\n-- changeset airgap:orders\n"
            + "CREATE TABLE orders (\n    id BIGINT -- id = ?\n);\n";

    @TempDir
    File root;

    // The fixtures written once the loop has inferred a system's schema as this changelog
    private List<String> afterInferring(final String system, final String changelog) throws IOException {
        final File loop = new File(root, "build/airgap-local-start");
        TextFiles.write(new File(loop, "schemas/" + system + ".changelog.sql"), changelog);
        final List<ExternalSystem> systems = LocalStartSettings.parse(SETTINGS, root).getSystems();
        return ChangelogFixtures.written(new SchemaFiles(root, loop), systems, new File(root, "resources"));
    }

    @Test
    void writesEachInferredSchemaBesideTheTestsThenAppendsWhatIsFoundSince() throws IOException {
        afterInferring("kept", CHANGELOG);
        final List<String> first = afterInferring("orders", CHANGELOG);
        final String found = CHANGELOG.replace("BIGINT -- id = ?", "BIGINT, -- id = ?\n    placed DATE -- placed < ?");
        final List<String> second = afterInferring("orders", found);
        assertAll(
                () -> assertThat(first).singleElement().asString()
                        .isEqualTo("[+] a database's schema and rows: orders/changelog.sql"),
                () -> assertThat(second).singleElement().asString().endsWith(", with what was found since added"),
                () -> assertThat(TextFiles.read(new File(root, "resources/airgap/orders/changelog.sql")))
                        .startsWith(CHANGELOG).endsWith("ALTER TABLE orders ADD COLUMN placed DATE; -- placed < ?\n"
                                + "-- rollback ALTER TABLE orders DROP COLUMN placed;\n"),
                () -> assertThat(new File(root, "resources/airgap/kept")).doesNotExist(),
                () -> assertThat(afterInferring("orders", found)).singleElement().asString().startsWith("[=] "));
    }
}
