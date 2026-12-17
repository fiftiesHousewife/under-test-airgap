package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each table the stand-in kept as the explorer started is classed by its rows then and the requests that wrote it.
class TableClassesTest {

    @Test
    void classesEachTableByItsRowsAtTheStartAndTheRequestsThatWroteIt(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-data-start.jsonl"), String.join("\n",
                "{\"table\":\"currencies\",\"data\":\"bank/currencies@1-40,42\"}",
                "{\"table\":\"settings\",\"data\":\"bank/settings@1\"}",
                "{\"table\":\"clients\",\"data\":\"bank/clients@\"}",
                "{\"table\":\"notes\",\"data\":\"bank/notes@\"}", "").getBytes(StandardCharsets.UTF_8));
        TableClasses.write(folder.resolve("calls-sql.jsonl").toFile(), behaviours(folder).toFile());
        assertThat(new String(Files.readAllBytes(folder.resolve("calls-tables.json")), StandardCharsets.UTF_8))
                .isEqualTo("{\"tables\":["
                        + "{\"database\":\"bank\",\"table\":\"currencies\",\"class\":\"reference\","
                        + "\"rows_at_start\":41,\"read_by\":1,\"written_by\":0},"
                        + "{\"database\":\"bank\",\"table\":\"settings\",\"class\":\"configuration\","
                        + "\"rows_at_start\":1,\"read_by\":1,\"written_by\":1},"
                        + "{\"database\":\"bank\",\"table\":\"clients\",\"class\":\"transactional\","
                        + "\"rows_at_start\":0,\"read_by\":1,\"written_by\":2},"
                        + "{\"database\":\"bank\",\"table\":\"notes\",\"class\":\"empty\",\"rows_at_start\":0,"
                        + "\"read_by\":0,\"written_by\":0}]}\n");
    }

    // Two requests: one reads the currencies and writes a client, the other writes the settings and a client
    private static Path behaviours(final Path folder) throws IOException {
        return Files.write(folder.resolve("behaviours.json"), ("{\"behaviours\": [\n"
                + "{\"reads\":[\"currencies\",\"clients\"],\"writes\":[\"clients\"]},\n"
                + "{\"reads\":[\"settings\"],\"writes\":[\"settings\",\"clients\"]}]}")
                .getBytes(StandardCharsets.UTF_8));
    }
}
