package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each foreign key column H2 holds is written beside the data's log, with the column it refers to and whether it may
// be null; and each text column, with its most characters
class SchemaColumnsTest {

    @TempDir
    Path folder;

    @Test
    void writesEachTextColumnsMostCharacters() throws Exception {
        final File log = folder.resolve("calls-data.jsonl").toFile();
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:text_columns")) {
            final DirectDatabase database = new DirectDatabase(connection);
            database.run(Sql.of("CREATE TABLE products (id BIGINT PRIMARY KEY, short_name VARCHAR(4), code CHAR(2))"));
            SchemaColumns.loggedBeside(database, "tenant", log);
        }
        assertThat(Files.readAllLines(folder.resolve("calls-columns.jsonl"), StandardCharsets.UTF_8))
                .containsExactly("{\"database\":\"tenant\",\"table\":\"products\",\"column\":\"code\","
                        + "\"most_characters\":2}",
                        "{\"database\":\"tenant\",\"table\":\"products\",\"column\":\"short_name\","
                        + "\"most_characters\":4}");
    }

    @Test
    void writesEachKeyColumnWithItsParentAndWhetherItMayBeNull() throws Exception {
        final File log = folder.resolve("calls-data.jsonl").toFile();
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:key_columns")) {
            final DirectDatabase database = new DirectDatabase(connection);
            database.run(Sql.of("CREATE TABLE products (id BIGINT PRIMARY KEY)"));
            database.run(Sql.of("CREATE TABLE users (id BIGINT PRIMARY KEY)"));
            database.run(Sql.of("CREATE TABLE loans (id BIGINT PRIMARY KEY, product_id BIGINT REFERENCES products (id),"
                    + " created_by BIGINT NOT NULL REFERENCES users (id))"));
            SchemaColumns.loggedBeside(database, "tenant", log);
        }
        assertThat(Files.readAllLines(folder.resolve("calls-foreign-keys.jsonl"), StandardCharsets.UTF_8))
                .containsExactly("{\"database\":\"tenant\",\"table\":\"loans\",\"column\":\"created_by\","
                        + "\"refers_to\":\"users\",\"refers_to_column\":\"id\",\"nullable\":false}",
                        "{\"database\":\"tenant\",\"table\":\"loans\",\"column\":\"product_id\","
                        + "\"refers_to\":\"products\",\"refers_to_column\":\"id\",\"nullable\":true}");
    }

    @Test
    void writesEachPrimaryKeyColumnAndEachDateTimeAndUuidColumn() throws Exception {
        final File log = folder.resolve("calls-data.jsonl").toFile();
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:made_columns")) {
            final DirectDatabase database = new DirectDatabase(connection);
            database.run(Sql.of("CREATE TABLE rates (id BIGINT PRIMARY KEY, name VARCHAR(9), created TIMESTAMP,"
                    + " token UUID)"));
            SchemaColumns.loggedBeside(database, "tenant", log);
        }
        assertThat(Files.readAllLines(folder.resolve("calls-made-columns.jsonl"), StandardCharsets.UTF_8))
                .containsExactly("{\"database\":\"tenant\",\"table\":\"rates\",\"column\":\"created\","
                        + "\"made\":\"time\"}",
                        "{\"database\":\"tenant\",\"table\":\"rates\",\"column\":\"id\","
                        + "\"made\":\"primary-key\"}",
                        "{\"database\":\"tenant\",\"table\":\"rates\",\"column\":\"token\","
                        + "\"made\":\"time\"}");
    }
}
