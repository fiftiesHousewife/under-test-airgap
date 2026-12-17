package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each try's sources and each row the explorer made with SQL, or failed to, is a line naming the create
class SourcesLogTest {

    private static final String ROW = "{\"line\":\"row\",\"create\":\"POST /clients\",\"table\":\"m_office\","
            + "\"looked_up_by\":\"id\",\"conditions\":{\"id\":\"1466167\"},\"avoided\":[\"1\",\"2\"],";

    @Test
    void writesALineForEachTryAndEachRowWithTheCreate(@TempDir final Path folder) throws IOException {
        final SourcesLog log = new SourcesLog(folder.toFile()).askedBy(() -> "POST /clients");
        final RowConditions office = RowConditions.builder().table("m_office").lookedUpBy("id")
                .own(Collections.singletonMap("id", "1466167")).avoided(Set.of("2", "1")).build();
        log.tried("POST /clients", "41", Collections.singletonMap("officeId", "plain"));
        log.made(office, "6");
        log.failed(office, "Value too long");

        assertThat(Files.readAllLines(new File(folder.toFile(), SourcesLog.FILE).toPath(), StandardCharsets.UTF_8))
                .containsExactly("{\"line\":\"try\",\"create\":\"POST /clients\",\"request_id\":\"41\","
                        + "\"sources\":{\"officeId\":\"plain\"}}", ROW + "\"id\":\"6\"}",
                        ROW + "\"failure\":\"Value too long\"}");
    }

    @Test
    @DisplayName("A try's rules are a line of their own, by the request's id, each field with its rules")
    void writesALineOfEachTrysRules(@TempDir final Path folder) throws IOException {
        final SourcesLog log = new SourcesLog(folder.toFile());
        log.ruled("POST /loans", "42", Collections.singletonMap("term", Collections.singletonList(
                Collections.singletonMap("keyword", "maximum"))));

        assertThat(Files.readAllLines(new File(folder.toFile(), SourcesLog.FILE).toPath(), StandardCharsets.UTF_8))
                .containsExactly("{\"line\":\"rules\",\"create\":\"POST /loans\",\"request_id\":\"42\","
                        + "\"fields\":{\"term\":[{\"keyword\":\"maximum\"}]}}");
    }
}
