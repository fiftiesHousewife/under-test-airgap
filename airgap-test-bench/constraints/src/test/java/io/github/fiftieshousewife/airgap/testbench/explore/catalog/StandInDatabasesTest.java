package io.github.fiftieshousewife.airgap.testbench.explore.catalog;


import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.assertThat;

// The agent adds a line for each database each time the application starts, so a file beside a record the loop
// started the application for twice holds the first start's servers, gone, before the second's
class StandInDatabasesTest {

    @Test
    void keepsTheNewestServerOfEachDatabase(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-h2-servers.jsonl"), Arrays.asList(
                "{\"database\":\"jdbc:h2:mem:tenants\",\"url\":\"jdbc:h2:tcp://localhost:1/a\"}",
                "{\"database\":\"jdbc:h2:mem:main\",\"url\":\"jdbc:h2:tcp://localhost:2/b\"}",
                "{\"database\":\"jdbc:h2:mem:tenants\",\"url\":\"jdbc:h2:tcp://localhost:3/c\"}",
                "{\"database\":\"jdbc:h2:mem:main\",\"url\":\"jdbc:h2:tcp://localhost:4/d\"}"),
                StandardCharsets.UTF_8);

        assertThat(StandInDatabases.listedIn(folder.resolve("calls-h2-servers.jsonl").toFile()))
                .extracting(StandInDatabase::getUrl)
                .containsExactly("jdbc:h2:tcp://localhost:3/c", "jdbc:h2:tcp://localhost:4/d");
    }
}
