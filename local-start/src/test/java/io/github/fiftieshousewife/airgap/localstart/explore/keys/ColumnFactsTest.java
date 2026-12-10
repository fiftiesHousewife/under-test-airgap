package io.github.fiftieshousewife.airgap.localstart.explore.keys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The column each foreign key column refers to and each text column's most characters, read from the logs beside the
// SQL record as they grow, in lower case
class ColumnFactsTest {

    @Test
    void readsTheColumnEachKeyColumnRefersToFromTheLogBesideTheRecordWrittenAfterwards(@TempDir final Path folder)
            throws IOException {
        final ColumnFacts keys = ColumnFacts.beside(folder.resolve("calls-sql.jsonl").toFile());
        final boolean before = keys.referredBy("orders.customer_id").isPresent();
        Files.write(folder.resolve("calls-foreign-keys.jsonl"), ("{\"database\":\"shop\",\"table\":\"ORDERS\","
                + "\"column\":\"CUSTOMER_ID\",\"refers_to\":\"CUSTOMER\",\"refers_to_column\":\"ID\"}\n")
                .getBytes(StandardCharsets.UTF_8));
        assertAll(
                () -> assertThat(before).isFalse(),
                () -> assertThat(keys.referredBy("orders.customer_id")).contains("customer.id"),
                () -> assertThat(keys.referredBy("orders.id")).isEmpty());
    }

    @Test
    void readsEachTextColumnsMostCharacters() {
        final ColumnFacts facts = ColumnFacts.read("", "{\"database\":\"shop\",\"table\":\"PRODUCTS\","
                + "\"column\":\"SHORT_NAME\",\"most_characters\":4}\n");
        assertAll(
                () -> assertThat(facts.mostCharacters("products.short_name")).hasValue(4),
                () -> assertThat(facts.mostCharacters("products.id")).isEmpty());
    }
}
