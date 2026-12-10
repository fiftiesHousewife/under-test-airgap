package io.github.fiftieshousewife.airgap.localstart.explore.keys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The column each foreign key column refers to, read from the log beside the SQL record, in lower case
class ReferencedColumnsTest {

    @Test
    void readsTheColumnEachKeyColumnRefersToFromTheLogBesideTheRecord(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-foreign-keys.jsonl"), ("{\"database\":\"shop\",\"table\":\"ORDERS\","
                + "\"column\":\"CUSTOMER_ID\",\"refers_to\":\"CUSTOMER\",\"refers_to_column\":\"ID\"}\n")
                .getBytes(StandardCharsets.UTF_8));
        final ReferencedColumns keys = ReferencedColumns.beside(folder.resolve("calls-sql.jsonl").toFile());
        assertAll(
                () -> assertThat(keys.of("orders.customer_id")).contains("customer.id"),
                () -> assertThat(keys.of("orders.id")).isEmpty(),
                () -> assertThat(ReferencedColumns.beside(folder.resolve("other.jsonl").toFile())
                        .of("orders.customer_id")).isEmpty());
    }
}
