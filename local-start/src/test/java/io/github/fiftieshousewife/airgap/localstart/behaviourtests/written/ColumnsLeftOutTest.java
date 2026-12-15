package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A value a test's run makes afresh is left out of the rows a test compares by its form: a UUID, a salted password
// hash, a random key, a key of hexadecimal digits as a UUID without its dashes; a value a person or the explorer wrote
// is compared
class ColumnsLeftOutTest {

    @Test
    void comparesAValueThatHasTheFormOfOneARunMakesAfreshByThatForm(@TempDir final Path folder) {
        final ColumnsLeftOut leftOut = ColumnsLeftOut.in(folder.toFile());
        final List<String> values = Arrays.asList("lXFFuCznYwgoops2LXBh", "6c1a3f52-58fb-4c07-9d3f-b8c1c0c1a7e4",
                "$2a$10$66vMY9ipk4zEXnC7rW3V6usMhhtxB/DGvkRprwtiOKB7AzNfgajB2", "Administrator", "ag5bn2",
                "orderreference2024", "ORDER2024REFERENCE", "Short1aB", "09c739bd83ab4bd6805233408b9bbd2a",
                "2024123120241231", "deadbeefcafebabe");

        assertThat(values.stream().map(value -> leftOut.formOf("db/jhi_user", "reset_key", value)
                .map(form -> form.code().toString()).orElse("")).collect(Collectors.toList())).containsExactly(
                "org.hamcrest.Matchers.matchesPattern(\"[0-9A-Za-z]{20}\")",
                "org.hamcrest.Matchers.matchesPattern(\"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
                        + "-[0-9a-fA-F]{12}\")",
                "org.hamcrest.Matchers.startsWith(\"$2a$\")", "", "", "", "", "",
                "org.hamcrest.Matchers.matchesPattern(\"[0-9A-Za-z]{32}\")", "", "");
    }

    // A column filled afresh, such as the one who checked a command, that the explored run left empty may be filled
    // in a test's run, so it isn't compared; one it filled is compared as set
    @Test
    void leavesOutAColumnFilledAfreshThatTheRunLeftEmpty(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-made-columns.jsonl"), Arrays.asList(
                "{\"database\":\"db\",\"table\":\"commands\",\"column\":\"id\",\"made\":\"primary-key\"}",
                "{\"database\":\"db\",\"table\":\"commands\",\"column\":\"checked_on\",\"made\":\"time\"}"),
                StandardCharsets.UTF_8);
        final ColumnsLeftOut leftOut = ColumnsLeftOut.in(folder.toFile());
        assertAll(
                () -> assertThat(leftOut.leavesOut("db/commands", "id", "7")).isTrue(),
                () -> assertThat(leftOut.leavesOut("db/commands", "checked_on", null)).isTrue(),
                () -> assertThat(leftOut.leavesOut("db/commands", "checked_on", "2026-01-01")).isFalse(),
                () -> assertThat(leftOut.leavesOut("db/commands", "action", null)).isFalse());
    }
}
