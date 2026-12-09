package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseNamesTest {

    private static final List<ExternalSystem> SYSTEMS = Arrays.asList(
            ExternalSystem.builder().id("orders-db").addresses(Collections.singletonList("db.example.invalid:5432"))
                    .build(),
            ExternalSystem.builder().id("hr-db")
                    .addresses(Collections.singletonList("jdbc:oracle:thin:@//hr.example.invalid:1521/HR")).build());

    @TempDir
    Path folder;

    @Test
    void mapsEachDatabaseTheRunsOpenedToItsSystemsIdByTheAddressItWasHeadedFor() throws IOException {
        report(folder, "{\"kind\":\"database\",\"target\":\"jdbc:postgresql://db.example.invalid:5432/orders\","
                + "\"outcome\":\"redirected\",\"redirected_to\":\"jdbc:h2:mem:orders;MODE=PostgreSQL\"}",
                "{\"kind\":\"database\",\"target\":\"jdbc:postgresql://other.example.invalid:5432/other\","
                + "\"outcome\":\"redirected\",\"redirected_to\":\"jdbc:h2:mem:other\"}");
        report(Files.createDirectory(folder.resolve("second-start")), "{\"kind\":\"database\",\"target\":"
                + "\"jdbc:oracle://hr.example.invalid:1521/HR\",\"outcome\":\"redirected\","
                + "\"redirected_to\":\"jdbc:h2:mem:HR;MODE=Oracle\"}");
        assertThat(DatabaseNames.fileFor(folder.toFile(), SYSTEMS, Layout.GENERATED))
                .containsOnly(Map.entry(Layout.GENERATED.resources() + DatabaseNames.FILE,
                        "HR=hr-db\norders=orders-db\n"));
    }

    @Test
    void writesNoFileWhenNoConnectionWasSentToH2() throws IOException {
        assertThat(DatabaseNames.fileFor(new File(folder.toFile(), "none"), SYSTEMS, Layout.GENERATED)).isEmpty();
    }

    private static void report(final Path in, final String... lines) throws IOException {
        Files.write(in.resolve("calls.jsonl"), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    }
}
