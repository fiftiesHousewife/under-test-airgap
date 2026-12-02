package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The rows a project keeps take the place of a table's made-up row once the table and every column they name are
// inferred; until then each is written as a comment saying what is missing; a table with none keeps its made-up row.
class KeptRowsTest {

    private static InferredSchema schema() {
        final Recorded recorded = new Recorded();
        recorded.add((Map<?, ?>) JsonText.parse("{\"line\":\"statement\",\"id\":\"a\",\"sql\":\"SELECT id, username,"
                + " password FROM t_user WHERE username = ?\",\"placeholders\":[\"param\"]}"));
        recorded.add((Map<?, ?>) JsonText.parse("{\"line\":\"statement\",\"id\":\"b\",\"sql\":\"SELECT name FROM"
                + " bc_region\",\"placeholders\":[]}"));
        return Inference.of(recorded);
    }

    @Test
    void writesEachKeptRowOnceItsTableAndColumnsAreInferred(@TempDir final Path folder) throws IOException {
        final Path rows = folder.resolve("bos.rows.sql");
        Files.write(rows, ("-- a user the login needs\nINSERT INTO t_user (id, username, password)\n  VALUES ('u1',"
                + " 'admin', '21232f297a57a5a743894a0e4a801fc3');\nINSERT INTO t_user (id, salary) VALUES ('u2', 1);\n"
                + "INSERT INTO auth_role (id) VALUES ('r1');\n").getBytes(StandardCharsets.UTF_8));
        final String written = SampleRows.of(schema(), KeptRows.read(rows.toFile()));
        assertAll(
                () -> assertThat(written).contains("INSERT INTO bc_region (name) VALUES ('airgap');\n",
                        "-- the rows the project keeps\nINSERT INTO t_user (id, username, password)   VALUES ('u1',"
                                + " 'admin', '21232f297a57a5a743894a0e4a801fc3');\n",
                        "-- airgap: a kept row not made yet, since t_user has no column salary\n",
                        "-- airgap: a kept row not made yet, since no table auth_role is inferred"),
                () -> assertThat(written).doesNotContain("INSERT INTO t_user (id, username, password) VALUES"
                        + " ('airgap'"),
                () -> assertThat(SampleRows.of(schema(), KeptRows.read(folder.resolve("none.sql").toFile())))
                        .contains("INSERT INTO t_user (id, username, password) VALUES (1, 'airgap', 'airgap');")
                        .doesNotContain("kept"));
    }
}
